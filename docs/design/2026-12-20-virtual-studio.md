# YUMG Virtual Studio 设计文档

状态：Draft，2026-12-20  
负责人：YUMG 维护者  
适用仓库：`yumengjh/yumg-virtual-studio`

## 0. 变更记录

| 版本 | 日期 | 变化 | 原因 |
| --- | --- | --- | --- |
| 0.1.0 | 2026-12-20 | 建立 monorepo 边界、Scene/Session、用户点数和上游成本池设计 | MVP 立项 |

## 1. 阅读方式和证据分层

### 1.1 已验证事实

这些内容必须能在源代码、官方文档或运行测试中复核。

- 前端启动模板是 TanStack Start，浏览器端使用 React/TypeScript。
- 虚拟试穿参考项目已经采用实时会话、上游凭证保护、参考图临时存储和状态机思路。
- 新项目后端目标是 Kotlin，首期数据库是 SQLite，媒体对象不直接放 SQLite。
- XMAX 是第一家实时视频上游，永久凭证只允许后端使用，浏览器只拿短期会话凭证。
- 注册用户默认获得 100 个平台点数。平台点数与上游 provider credits 分开记账。

### 1.2 设计推断

这些是本仓库当前的工程决策，后续若证据变化，应通过 ADR 修改。

- 控制面由 Ktor 3 + Kotlin 2.x + kotlinx.serialization + Exposed 组成。
- SQLite 通过 Flyway 管理迁移，单实例部署时用 WAL 和文件锁。迁移 PostgreSQL 时保留领域表和幂等键。
- 每个可玩的玩法都是 `SceneTemplate`。角色替换、虚拟换衣和风格切换只是首批模板，不在 API 中硬编码成三套流程。
- WebRTC/视频视图和 XMAX SDK 只在浏览器 client-only 模块初始化。服务端负责会话、权限、点数预扣、状态和结算。
- 用户操作使用 `Action` 记录。动作可重复提交，服务端必须用幂等键返回相同结果。

### 1.3 待确认项

- XMAX 账号所在区域、实际模型版本、价格和保留政策。global 文档与中文区域资料出现过模型/价格差异，所有费率必须从账号的 rate card 或 API 响应读取，不能写死网页价格。
- XMAX usage/status 查询是否最终一致、是否提供稳定的 webhook 契约。MVP 以主动查询/轮询为结算兜底，webhook 只能作为加速通道。
- XMAX temporary key 的真实 TTL、并发限制和 WebView 兼容性。
- 隐私政策、内容审核边界、媒体保留期限和用户删除请求的 SLA。
- iOS/Android WebView 是否允许所需的摄像头权限、WebRTC 编解码和后台行为。

## 2. 产品边界

### 2.1 MVP 目标

用户注册后获得 100 点，选择一个 Scene，完成预检并启动一次实时会话。用户可以在会话中进行已授权的动作，获得角色替换、虚拟换衣或风格切换结果。会话结束后看到本次点数消耗和状态。

管理者可以发布/停用 Scene、查看会话与结算、管理用户点数、维护 XMAX 账户池和查看审计记录。

### 2.2 非目标

- 首期不提供社交 feed、公开作品社区、创作者分成或多人同屏。
- 首期不把完整 XMAX SDK 暴露成公共 API。
- 首期不承诺长时录像、离线批处理或自动训练用户模型。
- 首期不把 provider 价格写入前端。前端只展示平台点数。

## 3. 信息架构

```text
公开区
  /             产品介绍和可用 Scene
  /scenes/:slug Scene 说明、隐私提示、预检入口
认证区
  /app          我的会话、点数余额、最近结果
  /session/:id  实时视频视图、动作面板、状态和停止
  /account      账号、同意记录、删除请求
管理区
  /admin        仪表盘
  /admin/scenes
  /admin/sessions
  /admin/users
  /admin/providers
```

## 4. Monorepo 边界

```text
apps/
  web/                  TanStack Start，公开页和用户/管理 UI
  api/                  Ktor 应用，认证、Scene、Session、账本、管理 API
packages/
  contracts/            JSON Schema、TypeScript 类型、OpenAPI 生成产物
  config/               lint、format、共享运行时配置解析
docs/
  design/               本文和版本化设计
  adr/                  架构决策记录
  operations/           本地、部署、备份、排障
infra/
  docker/               API/SQLite 本地容器和反代示例
  migrations/           Flyway SQL（生产源文件在 apps/api）
```

`apps/api` 不依赖 `apps/web`。`packages/contracts` 只包含可跨语言的协议和枚举，不把 Exposed 实体或 Kotlin 实现泄漏给浏览器。XMAX 适配器位于 API 的 provider 模块，前端只依赖短期 session ticket。

## 5. 关键模块

### 5.1 Web

- `sceneCatalog`：读取已发布模板并展示费用说明。
- `preflight`：摄像头、浏览器、网络、同意状态和余额检查。
- `sessionClient`：使用 API ticket 建立 XMAX client-only 连接。
- `actionPanel`：只渲染当前模板声明的动作，发送带幂等键的 action。
- `sessionState`：将 SSE/WebSocket 状态归一化，不自行推断已扣费状态。
- `admin`：管理接口只在服务端确认角色后显示。

### 5.2 API

- `auth`：注册、登录、刷新、退出、密码重置和设备会话。
- `scene`：模板查询、版本发布、停用和动作 schema。
- `session`：预检、创建、票据、状态、动作、停止和结算查询。
- `wallet`：余额、账本明细和管理员调整。
- `provider`：XMAX 账户池、健康、额度、租约和成本同步。
- `admin`：RBAC、审计、内容/模板审核和运维查询。

### 5.3 Provider adapter

```kotlin
interface RealtimeVideoProvider {
    suspend fun createSession(input: ProviderSessionInput): ProviderSession
    suspend fun issueTemporaryKey(session: ProviderSession): TemporaryProviderKey
    suspend fun applyAction(session: ProviderSession, action: ProviderAction): ProviderActionResult
    suspend fun stopSession(session: ProviderSession): ProviderStopResult
    suspend fun getUsage(session: ProviderSession): ProviderUsage
    suspend fun getStatus(session: ProviderSession): ProviderStatus
}
```

`XmaxProvider` 只在服务端使用永久 key 和 account pool。`FakeProvider` 用于本地、CI 和演示，不产生真实费用。未来 provider 只需实现 adapter，不改变 `Session` 和账本。

## 6. Scene Template

```json
{
  "slug": "virtual-wardrobe",
  "version": 1,
  "status": "published",
  "title": "虚拟换衣",
  "description": "把参考服装映射到实时角色上",
  "requiredInputs": ["camera", "reference_image"],
  "actions": [
    {"type": "change_outfit", "label": "换衣", "schema": {"itemId": "string"}},
    {"type": "change_style", "label": "换风格", "schema": {"style": "string"}}
  ],
  "pricing": {"reservePerMinute": 8, "actionCost": 1, "currency": "points"},
  "consent": ["camera", "reference-image-processing"]
}
```

模板版本不可原地改变计费和同意要求。发布新版本后，新会话读取新版本，旧会话继续引用原版本。

首批模板：

1. `character-replace`：角色替换。
2. `virtual-wardrobe`：虚拟换衣。
3. `style-shift`：风格切换。

## 7. Session 状态机

```text
LOCAL_PREVIEW
  -> PREFLIGHTED
  -> QUEUED
  -> CREATING
  -> CONNECTING
  -> WAITING_FRAME
  -> ACTIVE
  -> ACTION_PENDING -> ACTIVE
  -> STOPPING
  -> SETTLING
  -> CLOSED

任何付费阶段 -> FAILED
首帧/usage 无法确认 -> UNKNOWN -> RECONCILING -> CLOSED | REFUNDED | MANUAL_REVIEW
```

规则：

- `LOCAL_PREVIEW` 不消耗点数，不创建 provider session。
- `QUEUED` 预扣用户点数和 provider pool 预算，产生不可变 `reservation`。
- `WAITING_FRAME` 在首帧超时失败时释放预扣。已连接但 usage 未知时不能自动退款。
- `ACTIVE` 允许 action，但每个 action 需检查 session ownership、模板版本、动作 schema 和幂等键。
- `STOPPING` 禁止新 action。停止请求可重复调用。
- `SETTLING` 查询 provider usage，按实际 usage 结算；剩余预扣释放，差额记入 provider cost ledger。
- `UNKNOWN` 由后台 reconciliation job 继续查询。超过策略窗口进入人工复核，保留证据和原始 provider 响应。

## 8. API 契约

所有写操作返回 `requestId` 和 `idempotencyKey` 结果。错误统一为：

```json
{"error":{"code":"INSUFFICIENT_POINTS","message":"余额不足","requestId":"..."}}
```

### 8.1 用户

```text
POST /api/v1/auth/register
POST /api/v1/auth/login
POST /api/v1/auth/refresh
POST /api/v1/auth/logout
GET  /api/v1/me
GET  /api/v1/me/wallet
```

### 8.2 Scene

```text
GET  /api/v1/scenes
GET  /api/v1/scenes/{slug}
POST /api/v1/admin/scenes
POST /api/v1/admin/scenes/{id}/publish
POST /api/v1/admin/scenes/{id}/disable
```

### 8.3 Session

```text
POST /api/v1/sessions/preflight
POST /api/v1/sessions
POST /api/v1/sessions/{id}/ticket
GET  /api/v1/sessions/{id}
GET  /api/v1/sessions/{id}/events   # WebSocket 或 SSE
POST /api/v1/sessions/{id}/actions
POST /api/v1/sessions/{id}/stop
GET  /api/v1/sessions/{id}/settlement
```

`POST /sessions` 请求至少包含 `sceneSlug`、`sceneVersion`、同意记录 id、`idempotencyKey` 和客户端能力摘要。响应不包含永久 provider key，只包含短期 ticket 和 session id。

### 8.4 管理

```text
GET  /api/v1/admin/users
POST /api/v1/admin/users/{id}/wallet-adjustments
GET  /api/v1/admin/sessions
GET  /api/v1/admin/provider-accounts
POST /api/v1/admin/provider-accounts/{id}/disable
GET  /api/v1/admin/audit-events
```

## 9. SQLite 数据模型

所有表含 `created_at`、必要时含 `updated_at`。时间统一 UTC ISO-8601，金额统一整数最小单位。

核心表：

| 表 | 关键字段 | 说明 |
| --- | --- | --- |
| `users` | `id`, `email`, `password_hash`, `role`, `status` | 账号和 RBAC |
| `refresh_tokens` | `id`, `user_id`, `token_hash`, `expires_at`, `revoked_at` | 只存 hash |
| `consents` | `id`, `user_id`, `kind`, `policy_version`, `granted_at`, `revoked_at` | 摄像头/媒体/条款 |
| `scene_templates` | `id`, `slug`, `version`, `status`, `definition_json` | 不可变版本 |
| `sessions` | `id`, `user_id`, `scene_id`, `state`, `provider_session_id`, `started_at`, `closed_at` | 会话状态机 |
| `session_actions` | `id`, `session_id`, `idempotency_key`, `action_type`, `payload_json`, `status` | 动作幂等 |
| `wallets` | `user_id`, `available_points`, `reserved_points`, `version` | 乐观锁 |
| `wallet_ledger` | `id`, `user_id`, `session_id`, `type`, `amount`, `balance_after`, `idempotency_key` | 不可变账本 |
| `point_reservations` | `id`, `session_id`, `amount`, `status`, `expires_at` | 预扣/释放/结算 |
| `provider_accounts` | `id`, `provider`, `encrypted_secret`, `status`, `weight` | 账号池 |
| `provider_leases` | `id`, `account_id`, `session_id`, `leased_at`, `released_at` | 并发租约 |
| `provider_usage` | `id`, `session_id`, `raw_json`, `duration_ms`, `cost_units`, `observed_at` | 原始 usage 证据 |
| `provider_cost_ledger` | `id`, `account_id`, `session_id`, `cost_units`, `source` | 平台成本 |
| `audit_events` | `id`, `actor_id`, `kind`, `target_type`, `target_id`, `metadata_json` | 审计 |

`wallet_ledger` 和 `provider_cost_ledger` 不更新历史行。余额是快照，账本是事实；对账任务可从账本重建余额。

## 10. 点数结算与并发

### 10.1 注册赠送

注册事务内创建 wallet，并写入 `WELCOME_GRANT` +100。通过唯一约束 `user_id,type,grant_key` 防止重复赠送。

### 10.2 预扣、结算、退款

1. 事务锁定 wallet（SQLite 使用 `BEGIN IMMEDIATE` + `version` 检查）。
2. 计算模板上限与会话最大时长，写入 reservation，把 available 移到 reserved。
3. provider 创建失败且未产生 usage：写 `RELEASE`，退回 available。
4. 首帧前失败：按策略全额释放；已连接但 usage 不明：进入 UNKNOWN，不自动退款。
5. 结束后用 provider usage 计算实际用户点数。写 `SETTLE_DEBIT`，释放差额。
6. provider 费用独立写 `provider_cost_ledger`。绝不从用户账本反推真实 provider 价格。

### 10.3 幂等和重试

- 所有创建/停止/动作/调整写操作必须有客户端 `idempotencyKey`。
- `session_actions(session_id,idempotency_key)` 唯一。重复请求返回首次结果。
- reconciliation job 使用 `provider_session_id` 唯一，不能重复记成本。
- 客户端不自动重连付费会话。重连前先查询服务器状态。

## 11. Provider pool

账户密钥使用 KMS/环境密钥加密后存储，日志中永不输出。租约按并发和预算选择健康账户。每个账户保存最近错误、余额快照、速率限制和禁用原因。健康检查失败进入 `DEGRADED`，连续失败进入 `DISABLED`，管理员可恢复。

浏览器获得的 temporary key 绑定 `sessionId`、过期时间和一次性使用策略。后端对 ticket 做 audience、nonce、TTL 校验，provider adapter 负责将其转换为 XMAX Web SDK 可消费的格式。

## 12. 媒体、隐私和同意

- 参考图上传到私有对象存储，短 TTL signed URL 仅用于 provider 调用。
- 默认不保存视频帧。若模板要求保存，必须单独同意并显示保留期。
- 删除用户时先阻止新会话，再删除对象存储和可删除的会话元数据。财务/审计账本保留脱敏记录。
- 日志记录 hash、大小、mime 和 consent id，不记录原始人脸图或 prompt 中的敏感内容。
- 内容审核、未成年人限制和违法内容处理由 provider 与平台策略共同决定，最终条款待确认。

## 13. 安全

- 密码使用 Argon2id，refresh token 仅存 hash，access token 短 TTL。
- 管理 API 需要 `admin`/`operator` 角色和 CSRF 防护（cookie 模式）或严格 bearer scope。
- 任何 session/action 查询都按 user ownership 过滤。管理员操作写 audit event。
- 速率限制按 IP、user、scene 和 provider account 分层。
- 反序列化使用 contracts schema，禁止将任意 JSON 直接拼接 provider prompt。
- 敏感配置只来自环境或 secret store，`.env` 永不提交。

## 14. 限流、降级和可观测性

指标：注册/登录失败、活跃会话、首帧延迟、action 延迟、provider 错误率、UNKNOWN 数量、reservation 时长、点数余额、provider cost、重试次数。

日志字段：`requestId`, `userIdHash`, `sessionId`, `sceneSlug`, `providerAccountId`, `state`, `idempotencyKeyHash`。不记录 secret、token、原始媒体和完整 prompt。

降级顺序：停用高成本 Scene → 只允许 FakeProvider/演示 → 限制新会话 → 保留已运行会话停止能力。任何降级必须显示给用户，不默默扣费。

## 15. 测试策略

- 单元：状态机合法转移、点数算术、幂等键、wallet 并发冲突、provider adapter 映射。
- 集成：Ktor + SQLite Flyway 从空库启动，注册赠送 100 点，创建/停止/UNKNOWN reconciliation。
- 契约：contracts JSON Schema 与 Kotlin serialization、TypeScript client 一致。
- FakeProvider：可控首帧延迟、断线、usage 缺失和重复 webhook。
- 浏览器：未登录、预检拒绝、场景选择、会话状态、停止、余额不足和管理员权限。
- 安全：越权读取 session、重复结算、重放 ticket、日志泄漏扫描。
- 迁移演练：SQLite 备份/恢复、迁移 PostgreSQL 的 schema compatibility。

## 16. 部署和备份

本地：SQLite 文件挂载到 `data/`，FakeProvider 默认启用，前端代理 `/api` 到 Ktor。生产：API 容器、Web 部署、私有对象存储、反向代理 TLS。SQLite 只支持单 API writer，水平扩展前必须迁移 PostgreSQL 并引入分布式锁/队列。

备份：每日 SQLite 文件快照，备份前执行 checkpoint，保留 7/30/180 天分层副本；每月恢复演练。对象存储采用版本化和生命周期策略。备份不含 `.env` 明文，密钥单独备份。

## 17. 阶段计划

1. **骨架**：仓库结构、contracts、health、Flyway users/wallets/scenes/sessions、FakeProvider。
2. **闭环**：注册、100 点、Scene 列表、创建/停止会话、预扣/结算、Web 页面。
3. **XMAX adapter**：短期 key、status/usage 查询、错误映射和 sandbox 验证。
4. **管理和审计**：Scene 发布、provider pool、用户调整、audit、reconciliation job。
5. **上线准备**：真实计费核对、隐私/内容审核、WebView、备份恢复和压测。

## 18. TODO / 阻塞项

- [ ] 让 XMAX 账号确认区域 rate card、temporary key TTL、usage API 和 webhook 契约。
- [ ] 选择对象存储（S3/R2）并落地签名 URL adapter。
- [ ] 明确积分换算和退款政策，当前示例费率只是模板配置，不是 XMAX 价格。
- [ ] 完成真实 WebRTC/WebView 兼容性验证。
- [ ] 完成内容审核、年龄限制和数据删除政策。
- [ ] SQLite 到 PostgreSQL 的迁移脚本和双写演练。
- [ ] 生产 secret store、告警和值班 runbook。

