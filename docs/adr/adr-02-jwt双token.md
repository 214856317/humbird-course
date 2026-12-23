# 【ADR-02】JWT 双 Token vs Session

## 背景
第 1 季要给四个端（用户/商家/骑手/平台）提供登录能力。HTTP 无状态，服务端必须解决"下一次请求怎么知道你是谁"。同时课程第 2 季会拆微服务，鉴权方案不能到时候推倒重来。

## 备选方案
- 方案 A：Session + Cookie（Tomcat 内存 Session）
- 方案 B：单 Token（一个长时效 JWT，过期重新登录）
- 方案 C：JWT 双 Token（短时效 accessToken + 长时效 refreshToken）

## 对比维度
| 维度 | A（Session） | B（单 Token） | C（双 Token） |
|---|---|---|---|
| 服务端存储 | 有（内存/粘性路由） | 无 | 无 |
| 水平扩展 | 需 Session 共享 | 天然支持 | 天然支持 |
| 移动端携带 | Cookie 不友好 | Header 友好 | Header 友好 |
| 泄露风险 | 相对可控 | 长期有效，风险大 | access 仅 2h，风险可控 |
| 主动踢人 | 容易 | 难 | 难（需额外黑名单） |

## 决策及理由
选 C：JWT 双 Token。
1. accessToken 2 小时——即使被截获，损失窗口有限；
2. refreshToken 7 天只走 /auth/refresh 专用路径——用户体验不掉线，安全面收窄；
3. 无状态=拆服务时鉴权代码随 humbird-common 带走，第 2 季 02-03 再把校验下沉到网关。

## 代价与风险
- 代价：无法单方面作废已签发的 accessToken（登出只是客户端删 Token）；踢人/封号即时生效需要黑名单
- 退路：第 2 季在网关加 Redis 黑名单过滤器（02-03 课后作业方向）；refresh 环节查库校验用户 status，封号用户刷不了新 Token
- 教学：示范"安全方案是体验（不掉线）× 风险（泄露窗口）× 架构（可拆分）的三角权衡"
