# 部署与回滚

## 最小生产形态

反向代理 TLS → Ktor API（单实例）→ SQLite 持久卷；Web 部署到静态/边缘平台；媒体使用私有 S3/R2。管理端和 MCP/内部接口不能直接暴露。

## 发布前检查

1. CI 通过后备份 SQLite 和对象存储清单。
2. 执行 Flyway 迁移并确认 health/readiness。
3. 运行注册、预扣、FakeProvider 会话、停止、结算和 UNKNOWN reconciliation smoke test。
4. 检查日志未出现 token、secret、原始媒体和完整 prompt。

## 回滚

应用回滚到上一镜像，数据库只允许向前兼容迁移。若迁移不可逆，先恢复备份到新卷，禁止直接覆盖正在运行的数据库文件。

