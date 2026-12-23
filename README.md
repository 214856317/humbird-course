# 「蜂鸟生活」本地生活外卖平台实战课程

> 课程工程仓库。交付给学员的是：**课件 PPT + 本仓库对应讲次的可运行代码**（逐字稿/分镜表为讲师内部制作文档，不入库）。

## 原型体验

无需 Docker / MySQL，直接启动四端原型（纯内存数据，可完整点通业务闭环）：

```bash
mvn -pl humbird-prototype -am spring-boot:run
# 或 IDEA 直接运行 PrototypeApplication
```

访问 <http://localhost:8081/login.html>，超级账号 **admin / admin123**（假登录）。登录后顶栏可在四端间切换：

| 端 | 能做什么 |
|---|---|
| 用户端 | 仿外卖 App：底部 首页/购物车/我的 三 Tab；首页店铺两列卡片、店铺菜单、辣度×份量规格选择；购物车独立页（数量增减）；我的（订单支付/取消 + 收货地址增删设默认）；结算时下拉选地址 |
| 商家端 | 子 Tab：订单看板（实时统计）/ 订单（接单/出餐完成）/ 商品管理（新增 SPU、新增 SKU 属性组合） |
| 骑手端 | 子 Tab：抢单大厅 / 进行中配送 / 我的收入（统计卡 + 完成配送明细可对账） |
| 平台运营 | 子 Tab：平台看板 / 商家管理（审核）/ 平台订单（全平台订单状态） / 用户管理 / 骑手管理 |

闭环主线：**运营审核通过商家 → 用户下单支付 → 商家接单出餐 → 骑手抢单送达 → 各端看板/收入联动**。
核心教学代码在 `humbird-prototype/service/ProtoService.java`（订单状态机 + 库存三段联动 + order_state_log 留痕）。
课堂演示步骤见 `docs/prototype-说明.md` 第 2 节。

## 环境启动

```bash
docker compose up -d          # 一键启动 MySQL/Redis/RocketMQ/Nacos/ES/Kibana/Prometheus/Grafana
# MySQL 自动执行 sql/ 下的建表脚本（humbird 库）
cd humbird-single && mvn spring-boot:run
curl http://localhost:8080/api/health
```

- 版本锁定：JDK 17 / Spring Boot 3.2.5 / MyBatis-Plus 3.5.5 / 中间件版本见 docker-compose.yml，**课程期间不升级**
- 学员最低要求：16G 内存 + Docker Desktop

## 仓库结构

```
├── docker-compose.yml        # 全套中间件编排（00-02 讲素材）
├── sql/                      # 演进式建表脚本（V1 单体核心表 → 后续季追加）
├── docs/adr/                 # ADR 架构决策卡（课程配套，44 张）
├── humbird-common/           # 统一返回体/异常/错误码/TraceId（内置规范）
├── humbird-prototype/        # 四端业务闭环原型（内存数据，体感工具）
└── humbird-single/           # 第 1 季单体应用
```

## 分支与 tag 规范

- 每讲一个分支：`lesson/01-04`，从上一讲分支切出，保证讲次间 diff 连续
- 按季打 tag：`v1.0-single` → `v2.0-microservice` → `v3.0-highconcurrency` → `v4.0-production`
- main 分支始终是"最新一讲完成后的稳定态"

## 内置规范（00-02 讲内容）

1. 所有接口返回 `R<T>`；业务失败抛 `BusinessException(ErrorCode.XXX)`，由全局异常处理器统一转换
2. 错误码分段：0 成功 / 1xxx 通用 / 2xxx 用户 / 3xxx 商家 / 4xxx 订单 / 5xxx 支付
3. TraceId 过滤器已注册，所有日志自动携带 `[traceId=...]`，第 2 季跨服务透传
4. 日志 console pattern 已含 traceId；`map-underscore-to-camel-case` 开启
5. 金额一律 BIGINT 存"分"，禁止 Double/BigDecimal 混用

## 演进路线

| 季 | 形态 | 模块 |
|---|---|---|
| 第 1 季 | 单体 | humbird-single（本季所有业务功能） |
| 第 2 季 | 微服务 | 拆出 user/merchant/product/order/stock/promotion-service + gateway |
| 第 3 季 | 高并发 | + dispatch-service（骑手调度）、ShardingSphere、ES |
| 第 4 季 | 上线 | K8s 部署清单、CI/CD 流水线、监控配置 |
