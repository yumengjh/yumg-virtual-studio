# ADR 0001：使用 Scene Template 统一玩法

状态：Accepted  
日期：2026-12-20

## 决策

角色替换、虚拟换衣、风格切换都实现为版本化 `SceneTemplate`，动作由模板 schema 声明。

## 原因

新玩法只应新增模板和 provider action 映射，不应复制一套用户、会话、点数和管理接口。模板版本也能让旧会话继续引用原定义。

## 后果

模板 JSON schema 需要兼容性检查，发布流程需要管理员审核。复杂玩法可能需要模板专属扩展，但扩展仍必须走 adapter 边界。

