---
name: hiera-payment-debug
description: HiEra 支付流程排障。在支付提交失败、状态卡住、幂等异常、策略拒绝、审批未触发、协议不支持、前端报 4xx/5xx 时使用，按支付链路定位问题并给出证据。
---

# HiEra 支付流程排障

## 何时使用

用户报告以下问题时使用：

- 创建支付失败；
- 支付状态异常或停留在某状态；
- 幂等键重复/重复扣款疑虑；
- 商户或额度策略拒绝；
- 超金额未进入审批；
- 审批通过/拒绝后状态不更新；
- `PROTOCOL_UNSUPPORTED`、`PAYMENT_FAILED` 等错误；
- 前端请求失败但原因不明。

## 先收集证据

尽量获取：

- `paymentId` 与 `idempotencyKey`；
- 请求体：tenantId、agentId、merchant、amount、currency、purpose、mandateId、credential；
- 前端错误提示中的 `[CODE] message`；
- `GET /v1/payments/{id}` 响应；
- `GET /v1/ledger/{paymentId}` 响应；
- `GET /v1/approvals/pending` 响应（若应进入审批）；
- 端口信息：后端 18880，前端开发 3880。

不要根据前端单一错误弹窗直接改业务代码。

## 主链路检查

### 1. 请求是否到达正确后端

检查：
- 前端 Vite `/v1` 代理端口；
- 后端 `application.yml` 端口；
- smoke 脚本端口；
- 浏览器 Network 中实际 URL。

已知约定：后端 18880，前端 Vite 开发端口 3880 并代理 `/v1` 到 18880。

### 2. 幂等

`PaymentOrchestrator.submit()` 首先检查幂等键。

- 同一 key 重复提交应返回原结果，不应再执行协议。
- 如果“重试”每次生成新 key，幂等不会生效。
- 如果重复执行发生，检查 `PaymentRepository` 的 key 索引与状态迁移。

### 3. Mandate 与账本事件

当前实现：

- Submit 会写 `MANDATE_VERIFIED` 事件；
- 但提交阶段没有真正验签；
- AP2 协议执行时才调用 `MandateVerifier`；
- AP2 的 `MandateStore` 当前为空。

因此“账本里有 `MANDATE_VERIFIED`”不等于 Mandate 已验签。不要据此声称授权安全已生效。

### 4. 策略决策

`PolicyEvaluator` 按固定顺序判断：商户白名单 → 单笔 → 日累计 → 月累计 → 审批阈值。

检查 `POLICY_EVALUATED` 账本事件的 attributes 与拒绝原因。

特别注意：`PaymentController` 当前给 `spentToday` 和 `spentThisMonth` 传零值。日/月额度行为不可信，不能简单判定“策略引擎坏了”或“策略正常”。

### 5. 状态分支

| 状态 | 可能含义 |
| --- | --- |
| `PENDING` | 已保存，尚未继续编排 |
| `DECIDED` | 策略已决策但尚未进入后续状态 |
| `AWAITING_APPROVAL` | 已创建审批任务 |
| `EXECUTING` | 协议执行中 |
| `SUCCEEDED` | 协议返回成功 |
| `FAILED` | 协议返回失败 |
| `REJECTED` | 策略拒绝或人工拒绝 |
| `EXPIRED` | 超时 |

状态必须与账本事件一致。状态变了但账本缺失，优先怀疑写账本调用被绕过。

### 6. 协议解析

`ProtocolRegistry.resolve()` 取第一个 `supports(context)` 为真的协议。

- x402 认 `credential` 中 `x402/` 前缀。
- AP2 认 `ap2/` 前缀。
- 无匹配抛 `PROTOCOL_UNSUPPORTED`。
- 多插件识别规则重叠时，注册顺序决定结果。

执行失败会写 `PAYMENT_FAILED`，状态置 `FAILED`。真实 PSP 不存在，当前都是模拟结算。

### 7. 审批

审批流程：

1. 超阈值 → `AWAITING_APPROVAL`；
2. 创建 `ApprovalTask`；
3. `GET /v1/approvals/pending` 可看到；
4. `POST /v1/payments/{id}/approve` → 写 `APPROVED` → 执行协议；
5. `reject` → 写拒绝相关事件并置 `REJECTED`。

已知缺口：`ApprovalService.expireOverdue()` 未被定时调用，超时不会自动发生。

### 8. 前端展示

检查：

- `paymentsApi` / `approvalsApi` / `ledgerApi` 是否使用统一 axios；
- `StatusTag.vue` 是否认识当前状态；
- `LedgerTrail.vue` 是否认识当前事件类型；
- 前端类型是否与后端枚举一致；
- 审批按钮是否被 `auth.canApprove` 遮住；
- 错误是否被 `http.ts` 统一展示。

## 推荐排查顺序

1. 确认端口与请求 URL。
2. 取支付详情和账本事件。
3. 按主链路逐段比对状态和事件。
4. 查策略决策原因。
5. 查协议 credential 前缀与注册顺序。
6. 查审批任务是否存在。
7. 最后才检查 UI 映射和展示。

## 输出格式

排障结论应包含：

- 现象；
- 证据（接口响应、账本事件、日志）；
- 根因；
- 是当前 MVP 已知缺口还是新回归；
- 最小修复方案；
- 验证命令与实际结果。

不要在没有证据时把“内存存储”“端口冲突”“mock 状态”“策略零累计”混为一谈。
