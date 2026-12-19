# ADR 0004：XMAX 通过后端 adapter 和短期 ticket 接入

状态：Accepted  
日期：2026-12-20

## 决策

永久 XMAX key 只在 API provider adapter 使用。浏览器仅获得绑定到 session 的短期 ticket，并由 client-only SDK 建立实时连接。FakeProvider 提供 CI 和开发实现。

## 原因

不能把永久凭证打进浏览器或前端构建。XMAX API、价格和 usage 契约仍可能变化，adapter 可以隔离变化。

## 后果

必须确认 XMAX temporary key TTL、usage/status 和 WebView 能力。结算以服务端查询为准，客户端事件只能作为观测。

