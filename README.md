# YUMG Virtual Studio

虚实融合实时互动视频平台的 monorepo。它把场景模板、会话控制、用户权益与上游实时视频 provider 解耦，首个 provider 适配 XMAX，并提供 fake provider 供本地开发和测试。

## 目录

```text
apps/
  web/                 TanStack Start / React 前端
  api/                 Kotlin Ktor 控制面与 WebSocket
packages/
  contracts/           前后端共享的 API 约定与 schema
  config/              共享配置常量和环境变量解析
docs/
  design/              可审计的整体设计文档
  adr/                 架构决策记录
  operations/          本地开发、部署、排障和回滚
```

## 本地开发

需要 Node.js 22、pnpm 9.15.5、JDK 21。复制 `.env.example` 为 `.env`，再分别启动 API 和 Web。

```bash
pnpm install
pnpm dev:web

# 另一个终端
pnpm build:api
pnpm test:api
```

API 默认监听 `http://localhost:8080`，Web 默认由 TanStack Start 开发服务器提供。默认使用 fake provider，不需要 XMAX 密钥。接入真实 XMAX 前请阅读 `docs/design` 中关于临时 key、媒体同意、计费与对账的章节。

## 验证

```bash
pnpm check
```

CI 会在每次推送和 Pull Request 中执行前端 typecheck/build/test，以及 Kotlin API test/build。任何密钥只放在运行环境或 GitHub Actions Secrets，仓库只提交 `.env.example`。

## 产品边界

MVP 提供角色替换、虚拟换衣、风格切换三类 Scene Template。每个注册用户获得 100 点，用户点数与 XMAX 上游成本池分账。计费采用预扣、实际结算、释放余量和幂等对账，断线保留 `UNKNOWN` 状态等待服务端核对，不由客户端盲目重试付费会话。

详细的状态机、SQLite/Flyway 模型、HTTP/WebSocket 契约、安全、管理后台和迁移计划见 `docs/design/`。每个不可逆的架构取舍见 `docs/adr/`。
