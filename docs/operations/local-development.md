# 本地开发

## 前置条件

- JDK 21+
- Gradle 8+
- Node.js 20+
- pnpm 9+

## 启动

```bash
cp apps/api/.env.example apps/api/.env
pnpm install
./gradlew :apps:api:test
pnpm --dir apps/web dev
```

默认使用 FakeProvider 和 SQLite `./data/virtual-studio.db`。任何 XMAX key 只通过环境变量注入，不提交 `.env`。

## 常见检查

```bash
./gradlew :apps:api:flywayMigrate
./gradlew :apps:api:test
pnpm --dir apps/web typecheck
pnpm --dir apps/web build
git diff --check
```

