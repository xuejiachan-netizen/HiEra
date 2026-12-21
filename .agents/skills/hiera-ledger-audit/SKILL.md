---
name: hiera-ledger-audit
description: HiEra 账本与审计轨迹检查。在账本链完整性、哈希篡改、事件缺失、事件类型、支付时间线、账本前端展示或审计证据导出相关任务中使用。
---

# HiEra 账本与审计

## 何时使用

涉及以下任务时使用：

- `GET /v1/ledger/health` 返回异常；
- 账本事件缺失或顺序异常；
- 哈希链完整性、篡改检测；
- 新增账本事件类型；
- 支付详情时间线展示；
- 审计证据、导出、对账能力；
- `InMemoryLedger` 替换或测试。

## 账本不变量

账本当前是链式哈希结构。每条事件包含：

- `sequence`：递增序号；
- `paymentId`、`tenantId`；
- `type`：事件类型；
- `occurredAt`：ISO-8601 UTC 时间；
- `attributes`：结构化上下文；
- `previousHash`、`hash`：链指针与当前哈希。

不要绕过 `Ledger.append()` 手写事件对象；不要修改已追加事件；不要在测试外手动构造不一致的 hash。

## 当前实现状态

- 接口：`com.hiera.ledger.Ledger`
- 参考实现：`InMemoryLedger`
- 装配：`HieraConfiguration`
- 健康接口：`GET /v1/ledger/health`
- 支付事件查询：`GET /v1/ledger/{paymentId}`
- 前端：`ledgerApi.eventsFor`、`ledgerApi.health`、`LedgerTrail.vue`

`InMemoryLedger` 进程重启后丢失；它不是持久化审计存储。不要把它描述为生产不可篡改账本。

## 支付主链路应产生的事件

成功路径：

1. `MANDATE_VERIFIED`
2. `POLICY_EVALUATED`
3. `PAYMENT_SETTLED`

审批路径通常还包括审批相关事件（如 `APPROVED`）后再结算。

失败/拒绝路径应写入：

- `POLICY_EVALUATED`
- `PAYMENT_FAILED` 或对应拒绝事件

新增状态迁移时同步检查是否需要新增账本事件。

## 完整性排查

当 `chainIntact` 为 false：

1. 取完整事件序列，按 `sequence` 排序；
2. 检查是否存在跳号、重复序号；
3. 检查每条 `previousHash` 是否等于前一条 `hash`；
4. 检查 `hash` 是否由事件内容重新计算得到；
5. 确认是否有代码路径直接修改事件集合；
6. 若是多实例/持久化为后续方案，检查并发追加与顺序分配。

现有 `InMemoryLedgerTest` 覆盖链完整性与篡改检测；修改哈希逻辑必须更新测试。

## 新增事件类型流程

1. 在 `LedgerEventType` 增加枚举。
2. 确认哪个业务分支写入该事件，attributes 的字段与含义。
3. 同步前端 `frontend/src/types/index.ts` 的 `LedgerEventType`。
4. 同步 `LedgerTrail.vue` 的中文展示映射。
5. 如有需要，更新 `docs/requirements-spec.md` 与 `docs/frontend-requirements.md`。
6. 补测试：至少覆盖事件写入和展示回退。

未知事件类型必须在 UI 中回退为原始值，不要崩溃或隐藏事件。

## 前端展示规则

- `LedgerTrail.vue` 用 Element Plus Timeline。
- 事件类型使用中文标签映射。
- 哈希截断展示前 10 位，但详情/导出场景应保留完整值。
- 空事件列表用 `el-empty`，不要空白页。
- 完整性结果用 `el-alert` 明确展示。

## 持久化迁移原则

将账本从内存迁移到 PostgreSQL 等持久化实现时：

- 保持 `Ledger` 接口不变；
- 在 `HieraConfiguration` 替换实现；
- 用数据库事务保证 sequence 与事件原子写入；
- 对并发 append 做唯一约束或串行化；
- 保留 chain verification 能力；
- 增加迁移与回滚验证；
- 不把历史内存数据 pretending 成已持久化。

## 输出要求

审计相关改动必须说明：

- 新增/修改的事件类型；
- 写入位置；
- attributes 字段；
- 对哈希链的影响；
- 前端展示是否已同步；
- `mvn test` 与 smoke 的实际结果。
