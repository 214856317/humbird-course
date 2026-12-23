# humbird-prototype 四端原型说明

> 给学生的「体感」工具：**可完整点通一条业务闭环**——
> 运营审核商家 → 用户浏览/加购/下单/支付 → 商家接单/出餐 → 骑手抢单/送达 → 各端看板与收入联动。
> 独立模块，端口 8081，纯内存数据不落库（重启即清空），不污染 humbird-single（B 阶段正式带写工程）。

## 1. 启动与账号

```bash
mvn -pl humbird-prototype -am spring-boot:run   # 或 IDEA 运行 PrototypeApplication
# 访问 http://localhost:8081/login.html
```

- 超级账号：`admin / admin123`，唯一账号，假登录（内存 UUID token，存 `ConcurrentHashMap`，重启失效）
- 请求头 `X-Auth-Token` 校验，未登录访问 `/api/proto/**` 返回 401 并跳回登录页
- 配置文件只有 port 8081 + 应用名；`DataSourceAutoConfiguration` / `RedisAutoConfiguration` 已排除，不连 MySQL/Redis

## 2. 课堂闭环演示脚本（照着点即可）

1. **平台运营端 → 商家管理**：对「刘姐螺蛳粉」点【通过】→ 切到用户端刷新，商家列表多出这家店（audit_status 过滤的教学点）。
2. **用户端 → 首页**（仿外卖 App：底部 首页/购物车/我的 三个 Tab，店铺两列卡片可滚动）：进「黄焖鸡米饭·大学城店」→ 选「秘制黄焖鸡米饭」→ 规格弹窗选【微辣 + 大份】（¥27）→ 加入购物车；再点一份酸梅汤。
3. **用户端 → 购物车**（独立页，数量 ＋/－ 实时改）：点【去结算】→ 下拉选收货地址（默认地址已带出，可临时改）→ 填备注 → 提交订单（提示：待支付，库存已锁定）。
4. **用户端 → 我的 → 我的订单**：点【去支付】→ 提示支付流水号（payment_record.pay_no），状态变「待接单」；也可以先【取消订单】看锁定库存释放。同页下方「收货地址」可新增/设默认/删除（humbird_address 表的教学点）。
5. **商家端 → 订单**：看到这笔新单（待接单）→【接单】（制作中）→【出餐完成】（进入抢单大厅）；「订单看板」页的数字实时变化。
6. **骑手端 → 抢单大厅**：出现该单 →【抢单】（生成 delivery_order，配送中）→ 进行中配送里【确认送达】→ 我的收入页：收入卡 +1，明细表新增一行（可对账）。
7. **商家端 → 商品管理**：【新增 SPU】（如"藤椒鸡腿饭"）→【新增 SKU】（填价格/库存，加属性行 辣度=藤椒、份量=大份）→ 菜单表里立即出现该 SKU 及其规格组合（attr_key/attr_value/sku_attr_relation 三表结构的直观呈现）→ 切到用户端，这家店里就能选到新规格。
8. **平台运营端**：看板数字全部实时变化（GMV 口径 = 已支付及之后状态）；「平台订单」页可看全平台所有订单的状态流转；用户/骑手管理可启用/禁用。
9. **刻意演示一次失败**：对同一订单重复操作（如已出餐再点接单、重复送达），后端状态机校验返回「非法流转」toast——状态流转合法性 + order_state_log 留痕的教学点。

## 3. 页面与代码结构

| 内容 | 位置 | 说明 |
|---|---|---|
| 登录页 | `static/login.html` | admin/admin123 |
| 主壳 | `static/shell.html` | 四端 Tab + 全部交互（购物车/结算弹窗/SPU/SKU 表单/审核等） |
| 公共样式 | `static/css/proto.css` | #FFC300 主题 |
| 公共 JS | `static/js/proto.js` | toast、api()/send() fetch 封装（自动带 token/401 跳转）、金额格式化 |
| 内存库 | `data/ProtoStore.java` | 所有可变业务数据 + 种子数据，字段名对齐 15 张表 |
| 业务层 | `service/ProtoService.java` | **讲课核心类**：订单状态机、库存三段联动、审核、抢单防重 |
| 接口层 | `controller/` | UserController / MerchantController / RiderController / OpsController / StubAuthController |

前端仍为原生 HTML + CSS + 原生 JS（fetch），不引入任何框架/npm。

## 4. 订单状态机（ProtoStore 常量）

```
10 待支付 → 20 待接单 → 30 制作中 → 40 待取餐 → 50 配送中 → 60 已送达
    └────────→ 99 已取消（仅待支付可取消，释放锁定库存）
```

- 每次流转都校验「当前状态必须是期望的上一步」，否则抛 BusinessException（真实系统 = 乐观锁 `UPDATE ... WHERE status=?`）
- 每次流转写一条 order_state_log；支付成功写 payment_record（pay_no 唯一流水）
- 库存三段联动（ProtoStore.adjustStock）：下单 stock-qty/locked+qty → 支付 locked-qty/sales+qty → 取消 stock+qty/locked-qty

## 5. 接口清单

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | /api/auth/login · /logout · GET /me | 假登录 |
| GET | /api/proto/user/merchants | 商家列表（只含审核通过的） |
| GET | /api/proto/user/merchants/{id}/menu | 店铺菜单（分类→SPU→规格→SKU） |
| GET/POST | /api/proto/user/cart · /cart/change | 购物车查询/加购/改数量 |
| GET/POST | /api/proto/user/addresses · /{id}/default · /{id}/delete | 收货地址列表/新增/设默认/删除（humbird_address） |
| POST | /api/proto/user/orders | 结算下单（快照+锁库存+日志） |
| POST | /api/proto/user/orders/{no}/pay · /cancel | 模拟支付 / 取消 |
| GET | /api/proto/user/orders | 我的订单 |
| GET | /api/proto/merchant/dashboard · /orders · /menu | 看板（实时算）/ 订单 / 菜单 |
| POST | /api/proto/merchant/orders/{no}/accept · /ready | 接单 / 出餐完成 |
| POST | /api/proto/merchant/spus · /skus | 新增 SPU / 新增 SKU（含属性组合） |
| GET | /api/proto/rider/grab | 抢单大厅（所有待取餐订单） |
| POST | /api/proto/rider/grab/{no} | 抢单（生成 delivery_order，防重复抢） |
| GET | /api/proto/rider/delivering | 我的进行中配送 |
| POST | /api/proto/rider/deliveries/{no}/finish | 确认送达（订单完成+收入入账） |
| GET | /api/proto/rider/income | 收入统计（从完成配送单实时累计） |
| GET | /api/proto/rider/completed | 收入明细（已完成配送单逐条） |
| GET | /api/proto/ops/dashboard | 平台看板（实时聚合） |
| GET | /api/proto/ops/orders | 平台订单（全平台所有订单，倒序） |
| GET | /api/proto/ops/merchants/audit · POST …/{id}/audit/{pass} | 商家审核 |
| GET/POST | /api/proto/ops/users · /users/{id}/toggle | 用户管理 |
| GET/POST | /api/proto/ops/riders · /riders/{id}/toggle | 骑手管理（含动态状态/收入） |

## 6. 与 15 张表字段对应（口径唯一事实源：`sql/1A-03/V1__core_tables.sql`）

| 内存模型 | 表 | 说明 |
|---|---|---|
| store.merchants | humbird_merchant | merchant_no/store_name/status/audit_status |
| store.menus | product_category + product_spu + product_sku + attr_key/attr_value/sku_attr_relation | price/stock/locked_stock 单位**分**；sku.attributes 即关联表读模型 |
| store.cart | 购物车（真实系统放 Redis） | 按 SKU 合并数量 |
| store.orders / orderLogs / payRecords / deliveries | orders(+order_item 快照) / order_state_log / payment_record / delivery_order | 快照字段、pay_no 唯一、状态留痕一一对应 |
| store.riders / users | 骑手表语义 / humbird_user | 骑手累计收入真实系统在结算表 |

> 售后域（after_sale）本版未出页面，B 阶段补「售后审核」区块。

## 7. 明确简化点（讲给学生：简化是决策，没说的简化才是漏洞）

1. 内存数据不落库、重启清空；并发用 `synchronized(store.lock)` 粗粒度互斥——真实系统要行锁/乐观锁/Redis 锁。
2. 演示身份固定代持三个角色：用户=张三(1)、商家=黄焖鸡(1)、骑手=王师傅(101)，超管切 Tab 即"换身份"；无 RBAC。
3. 抢单防重是"先查后抢"，非原子——高并发抢单方案在第 3 季讲（Redis setnx/数据库唯一键）。
4. 无优惠/配送费计算模型：payAmount=totalAmount；配送费按订单号哈希 4~5.5 元演示。
5. 取消仅允许「待支付」；已支付退款走售后流程（B 阶段 after_sale）。
6. 页面视觉效果未做像素级验收，课堂上以实际运行为准。
