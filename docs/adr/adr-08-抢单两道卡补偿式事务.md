# 【ADR-08】抢单两道卡：本地消息表 + 命令事件的补偿式跨服务事务

> 状态：已采纳（2026-12-30 评审通过）｜ 对应阶段：Phase 5 fulfillment-service 落地
> 关联：ADR-05（订单状态机收口）、ADR-07（事件驱动，同套 MQ 设施）

## 背景

骑手抢单在单体内是**同一个本地事务里的两道卡**（`RiderOrderService.grab`）：

```
第一道卡：delivery_order 乐观锁署名
  UPDATE delivery_order SET rider_id=?, status=配送中
  WHERE id=? AND status=待接单          -- 谁的 affected=1 谁抢到（不超抢）
第二道卡：orders 状态 CAS 跟随
  UPDATE orders SET status=配送中 WHERE id=? AND status=已出餐
```

两道卡同生共死：第一道卡赢而第二道卡输（理论不可达但必须防御），本地事务回滚不留脏——"不假设不会发生，发生了也不会留脏"。

拆分后 delivery_order 在外卖域（fulfillment-service）、orders 在订单域（order-service），两表两库，本地事务不存在。

**四个约束**：① 不超抢（一单一骑手）② 最终一致（两库状态收敛）③ 单向依赖（外卖域→订单域，订单域绝不反向调外卖域）④ 可重试补偿（任何一步失败可安全重做）。

## 领域边界与单向依赖

```
merchant-service ──调──→ order-service        （接单/出餐，改 order 状态）
rider-service    ──调──→ 外卖域(自身)          （抢单，改 delivery_order）
外卖域           ──发MQ命令──→ order-service   （抢单成功后驱动订单域改状态）
order-service    ──✗──→ 不调 rider/外卖域      （只发事件，不反向依赖）
```

- `order.status` 由订单域状态机独占（ADR-05 纪律延续）；
- `delivery_order` 由商家出餐事件**异步生成** WAITING 配送单，进骑手大厅；
- 两表通过 `delivery_order.order_id` 关联，不共享库、不双写同一张表；
- 抢单的第一道强一致落在外卖域**本地库 CAS**（单库 ACID，CP），跨库部分走命令+补偿（BASE）。

## 备选方案

- 方案 A：配送单暂留订单库，fulfillment 只做骑手接入层，抢单事务留在 order-service 本地
- 方案 B：本地消息表 + MQ 命令 + 幂等 CAS + 对账补偿 Job（跨库，最终一致）
- 方案 C：Seata/TCC 分布式事务

## 对比维度

| 维度 | A（暂留订单库） | B（本地消息表+补偿） | C（Seata/TCC） |
|---|---|---|---|
| 不超抢 | 强（同库事务） | 强（外卖域本地 CAS） | 强 |
| 一致性 | 强一致 | 最终一致（对账兜底） | 强一致 |
| 边界纯粹性 | 差（表归属错位） | 好 | 好 |
| 复杂度 | 低 | 中（消息表+Job+幂等） | 高（独立 Server + 学习成本） |
| 运维成本 | 零 | 低（复用现有 RocketMQ） | 高 |
| 可演进性 | 拆分不彻底 | 彻底，秒杀课可平滑升级 | 彻底但过重 |

## 决策及理由

**选 B**。抢单必须实时定胜负（骑手在盯着大厅），不能用 ADR-07 式的纯异步事件——但跨库部分用"命令 + 本地消息表 + 幂等 CAS + 对账"达成最终一致，四个约束全覆盖：

### 抢单时序（Mermaid，可直接贴入支持 Mermaid 的文档/IDE）

```mermaid
sequenceDiagram
    autonumber
    actor Rider as 骑手App
    participant RS as rider-service(外卖域)
    participant DDB as 外卖域DB delivery_order
    participant LOG as delivery_grab_log(本地消息表)
    participant MQ as MQ
    participant OS as order-service(订单域)
    participant ODB as 订单域DB order
    participant JOB as 对账补偿Job

    Rider->>RS: POST /internal/delivery/{id}/grab (riderId, reqId)
    RS->>DDB: UPDATE delivery_order SET status='ASSIGNED', rider_id=? WHERE id=? AND status='WAITING'
    alt affected=1 抢到
        RS->>LOG: 同库事务写 grab_log(reqId, INIT) + 投递标记
        RS-->>Rider: 200 抢单成功
        RS->>MQ: 发 OrderAssignCommand(orderId, riderId, reqId)
        MQ->>OS: 投递
        OS->>ODB: 幂等(reqId) + CAS: UPDATE order SET status='RIDER_ASSIGNED', rider_id=? WHERE id=? AND status IN ('COOKED','WAIT_RIDER')
        OS-->>MQ: ACK（或已处理过=幂等吸收）
        OS->>MQ: 发 OrderAssignedEvent
        MQ->>RS: 外卖域消费，grab_log 置 DONE；推大厅/推送
    else affected=0 没抢到
        RS-->>Rider: 409 手慢了/状态不可抢
    end

    Note over MQ,OS: 分区/MQ 宕机时，order 未改
    JOB->>DDB: 扫 grab_log INIT 且超时
    JOB->>OS: 重发 Command 或调 /internal/orders/{id}/assigned 兜底
    OS->>ODB: 幂等 CAS，最终两边一致
```

### 关键设计点（四个约束如何落地）

1. **不超抢（CP）**：第一道卡是外卖域**本地库条件更新**，`affected=1` 唯一胜者——单库 ACID 保证，与单体完全同构。
2. **最终一致（BASE）**：跨库部分靠 `delivery_grab_log` 本地消息表（与第一道卡**同事务写入 INIT**，保证"抢到了必有命令待投递"）→ MQ `OrderAssignCommand` → 订单域幂等 CAS。任何一步断掉，对账 Job 扫 INIT 超时记录重发兜底。
3. **单向依赖**：外卖域只发命令不等待结果；订单域只发事件（OrderAssignedEvent）不调外卖域。grab_log 的 DONE 由消费事件回写，双向闭环但依赖单向。
4. **可重试补偿**：订单域 CAS 天然幂等（状态已改则 affected=0）+ `reqId` 消费幂等去重 → 命令可无限重发不产生副作用。极端失败进差错表 + 告警 + 人工。

### 关键代码骨架

```java
// rider-service：抢单（本地事务 = 第一道卡 + 本地消息表）
@Transactional
public GrabResult grab(Long deliveryId, Long riderId, String reqId) {
    int affected = deliveryOrderMapper.claimPool(deliveryId, riderId); // WHERE status='WAITING'
    if (affected == 0) return GrabResult.LOST;                         // 409 手慢了
    grabLogMapper.insert(new GrabLog(reqId, deliveryId, INIT));        // 同事务，抢到必有待投递
    return GrabResult.WON;                                             // 200；命令异步发
}

// 消费 OrderAssignedEvent → grab_log 置 DONE；对账 Job 扫 INIT 超时重发

// order-service：消费 OrderAssignCommand（幂等 + CAS）
@RocketMQMessageListener(topic = "order-assign-command", ...)
public void onMessage(OrderAssignCommand cmd) {
    if (dedupe.contains(cmd.getReqId())) return;                       // reqId 幂等
    int rows = orderMapper.casStatus(cmd.getOrderId(),
            OrderStatus.READY.getCode(), OrderStatus.DELIVERING.getCode()); // 8→3 CAS
    if (rows == 0) { /* 已被改走：查现状态定性——已分配=幂等吸收，否则差错表 */ }
    dedupe.mark(cmd.getReqId());
    eventPublisher.publish(OrderAssignedEvent.of(cmd));               // 外卖域消费置 DONE
}
```

## 代价与风险

- **代价 1（中间态可见）**：第一道卡署名成功到订单 CAS 之间，若系统快照（大厅/历史订单）恰好刷新，可见"已署名但订单仍已出餐"的数秒中间态。抢单场景无害。
- **代价 2（补偿是代码不是魔法）**：对账 Job / 差错表 / 告警是本方案的一部分而非可选项；砍掉它们 = 回到会留脏数据的裸奔状态。
- **代价 3（一致性延迟）**：极端情况下（MQ 拥塞 + Job 周期）两库状态收敛可能到分钟级；监控 `grab_log` INIT 滞留数，超阈值告警。
- **排期弹性**：若 Phase 5 排期紧张，可先落方案 A（配送单暂留订单库）保交付，本卡标注"两步走"，P6 后补 B——A→B 迁移只动 delivery_order 一张表。
- **监控指标**：grab_log INIT 平均滞留时长、CAS 失败后定性为"差错"的条数、对账 Job 修复量。
- 教学：与 ADR-07 对照——同为跨服务状态联动，回调场景选纯事件（允许延迟、网关重发兜底），抢单场景选"本地强一致 + 命令 + 补偿"（必须实时定胜负）。**方案差异全部来自业务约束差异，不是个人口味。**
