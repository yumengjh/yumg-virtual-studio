# ADR 0003：SQLite 作为 MVP 控制面数据库

状态：Accepted  
日期：2026-12-20

## 决策

MVP 用 SQLite + Flyway，单 API writer，数据文件持久化。达到水平扩展、写入压力或需要队列时迁移 PostgreSQL。

## 原因

首期需要快速可审计、低运维的控制面。领域表和迁移脚本保持关系模型，避免把 SQLite 特性泄漏到 API 合同。

## 后果

必须限制并发 writer，启用 WAL 和备份恢复演练。不能在 SQLite 阶段承诺多副本写入。

