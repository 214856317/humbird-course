package com.humbird.single.order.service;

import com.humbird.common.exception.BusinessException;
import com.humbird.common.result.ErrorCode;
import com.humbird.single.order.entity.OrderStateLog;
import com.humbird.single.order.entity.Orders;
import com.humbird.single.order.enums.OperatorType;
import com.humbird.single.order.enums.OrderStatus;
import com.humbird.single.order.mapper.OrderMapper;
import com.humbird.single.order.mapper.OrderStateLogMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 订单状态流转收口（ADR-05）：全系统唯一允许改 orders.status 的地方。
 * 调用方只报"意图"（要流转成什么），从哪来、合不合法由状态机查表回答；
 * 校验 → 更新 → 写 order_state_log 三步在同一事务，不可拆。
 * operator_type 取值见 OperatorType 枚举（1 用户 / 2 商家 / 3 系统 / 4 骑手）——调用方传枚举，不裸写数字。
 */
@Service
public class OrderFlowService {

    private final OrderMapper orderMapper;
    private final OrderStateLogMapper stateLogMapper;

    public OrderFlowService(OrderMapper orderMapper, OrderStateLogMapper stateLogMapper) {
        this.orderMapper = orderMapper;
        this.stateLogMapper = stateLogMapper;
    }

    /**
     * 状态流转唯一入口：查当前状态 → 查合法流转表 → 更新 + 留痕。
     * 非法流转抛 4002（订单状态不允许该操作）；重复操作天然被挡（第二次进来状态已不匹配）。
     * @return 流转后的最新订单
     */
    @Transactional
    public Orders transition(Long orderId, int toStatus,
                             int operatorType, Long operatorId, String remark) {
        Orders order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException(ErrorCode.ORDER_NOT_FOUND);
        }
        int from = order.getStatus();
        if (!OrderStatus.canTransitTo(from, toStatus)) {
            throw new BusinessException(ErrorCode.ORDER_STATE_ILLEGAL);
        }
        order.setStatus(toStatus);
        orderMapper.updateById(order);

        OrderStateLog log = new OrderStateLog();
        log.setOrderId(orderId);
        log.setFromStatus(from);
        log.setToStatus(toStatus);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setRemark(remark);
        stateLogMapper.insert(log);
        return order;
    }

    /**
     * 原子条件流转（CAS）：把"当前状态是否等于 fromStatus"的判断下推进 UPDATE 的 WHERE 条件，
     * 校验和写入在数据库行锁内一步完成，天然定胜负、防并发重复操作。
     * 与 transition 的分工：transition 先查后改，判断和写入之间有窗口，适合无竞争的确定性流转；
     * 本方法适合并发敏感、必须定胜负的场景——退款审核（两个管理员同时点通过，赢家才回滚库存）、
     * 超时关单 vs 支付回调赛跑、骑手抢单。
     * 注意：合法性由调用方断言 fromStatus（不查 canTransitTo 状态机表），fromStatus 传错即 0 行失败。
     * rows=0 时不区分"订单不存在"和"状态不匹配"，统一返回 false——
     * 是静默吸收（如退款驳回撞上已处理）还是转抛业务异常，由调用方按场景决定。
     * @return true = CAS 抢到流转（本事务内已更新 + 留痕）；false = 状态不匹配（含订单不存在 / 已被并发操作抢先）
     */
    @Transactional
    public boolean transitionIfStatus(Long orderId, int fromStatus, int toStatus, int operatorType, Long operatorId, String remark) {
        // CAS：update ... where id = ? and status = ?，返回影响行数即胜负（1 = 赢，0 = 输）
        int rows = orderMapper.casStatus(orderId, fromStatus, toStatus);

        if (rows == 0) {
            // 状态已被别人改掉（或订单不存在）：不动库存、不写日志，把裁决权还给调用方
            return false;
        }

        // 只有赢家才走到这里，fromStatus 与 DB 实际旧值必然一致，日志不会说谎
        OrderStateLog log = new OrderStateLog();
        log.setOrderId(orderId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setRemark(remark);
        stateLogMapper.insert(log);
        return true;
    }

    /**
     * 标记已支付（支付回调专用）：状态机流转到 PAID + 回写 pay_time，同一事务不可拆。
     * payTime 由支付域传入——回调到达时刻是支付域的事实，订单域只负责落库。
     * 非法流转（订单已取消等）由 transition 抛 4002，PayService 捕获后按幂等/差错定性。
     */
    @Transactional
    public void markPaid(Long orderId, java.time.LocalDateTime payTime) {
        Orders order = transition(orderId, OrderStatus.PAID.getCode(),
                OperatorType.SYSTEM.getCode(), null, "支付回调");
        order.setPayTime(payTime);
        orderMapper.updateById(order);
    }
}