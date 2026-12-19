# ADR 0002：用户点数与 provider 成本分账

状态：Accepted  
日期：2026-12-20

## 决策

用户点数使用 `wallet_ledger`，XMAX 或其他上游成本使用 `provider_cost_ledger`。两者不共享余额，也不通过网页价格直接换算。

## 原因

用户价格和上游价格会独立变化。provider usage 可能延迟或不完整，必须保留原始证据并可重对账。

## 后果

后台需要同时展示两套账。未知状态不能简单退款，必须有 reconciliation 和人工复核。

