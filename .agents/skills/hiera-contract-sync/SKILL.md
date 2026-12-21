---
name: hiera-contract-sync
description: HiEra 前后端 REST 契约同步规范。在新增或修改 /v1 API、DTO、错误码、支付状态、审批任务、账本事件、前端类型和 API service 时使用，防止后端实现、文档契约和前端类型漂移。
---

# HiEra 契约同步

## 何时使用

修改任何跨前后端的数据结构或接口时使用，包括：

- REST 路径、请求参数、查询参数、请求体、响应体；
- `PaymentStatus`、`LedgerEventType`、`ApprovalStatus` 等枚举；
- 错误码与 HTTP 状态映射；
- 支付、审批、账本、策略、租户、Agent、仪表盘 DTO；
- 前端 `types/index.ts` 与 `api/*.ts`。

## 权威关系

- 规划基线：`docs/frontend-requirements.md` §4 和 `docs/requirements-spec.md`。
- 当前事实：后端 Controller/DTO + 前端 service/types 的实际代码。
- 若文档与代码冲突，先报告冲突；不要静默覆盖。

## 当前真实接口

| 方法 | 路径 | 后端实现 | 前端 service |
| --- | --- | --- | --- |
| POST | `/v1/payments` | `PaymentController.submit` | `paymentsApi.create` |
| GET | `/v1/payments/{id}` | `PaymentController.get` | `paymentsApi.get` |
| GET | `/v1/payments?idempotencyKey=` | `PaymentController.getByIdempotencyKey` | `paymentsApi.byIdempotencyKey` |
| POST | `/v1/payments/{id}/approve` | `PaymentController.approve` | `paymentsApi.approve` |
| POST | `/v1/payments/{id}/reject` | `PaymentController.reject` | `paymentsApi.reject` |
| GET | `/v1/approvals/pending` | `OpsController.pendingApprovals` | `approvalsApi.pending` |
| GET | `/v1/ledger/{paymentId}` | `OpsController.ledgerFor` | `ledgerApi.eventsFor` |
| GET | `/v1/ledger/health` | `OpsController.ledgerHealth` | `ledgerApi.health` |

规划中但尚未实现：分页支付列表、策略 CRUD、租户/用户、Agent 列表、仪表盘指标。

## 统一响应规则

成功响应直接返回 DTO。失败响应：

```json
{ "code": "QUOTA_EXCEEDED", "message": "Daily limit would be exceeded" }
```

错误码集合：

`INVALID_REQUEST`、`QUOTA_EXCEEDED`、`MERCHANT_NOT_ALLOWED`、`INVALID_MANDATE`、`DUPLICATE_REQUEST`、`APPROVAL_TIMEOUT`、`PROTOCOL_UNSUPPORTED`、`PAYMENT_FAILED`、`NOT_FOUND`。

新增错误码时同步：

1. `backend/hiera-common/.../error/ErrorCode.java`
2. `backend/hiera-api/.../error/ApiExceptionHandler.java`
3. `frontend/src/types/index.ts` 中的错误码类型（若已建模）
4. 需要友好文案的页面或 i18n 资源（当前 i18n 尚未建立）

## 枚举同步规则

支付状态当前有 8 个：

`PENDING`、`DECIDED`、`AWAITING_APPROVAL`、`EXECUTING`、`SUCCEEDED`、`FAILED`、`REJECTED`、`EXPIRED`。

同步检查点：

- Java：`hiera-common/.../PaymentStatus.java`
- TypeScript：`frontend/src/types/index.ts`
- 展示：`frontend/src/components/payment/StatusTag.vue`
- 文档：`docs/frontend-requirements.md` §4.1
- 测试：`StatusTag.spec.ts`

账本事件类型同步检查点：

- Java：`hiera-ledger/.../LedgerEventType.java`
- TypeScript：`frontend/src/types/index.ts`
- 展示：`frontend/src/components/payment/LedgerTrail.vue`
- 文档：`docs/requirements-spec.md` 与前端契约文档

## DTO 变更流程

1. 先写清字段、类型、可空性、枚举值与示例 JSON。
2. 后端在 `com.hiera.api.dto` 修改 DTO；不要直接暴露领域 record。
3. 前端在 `src/types/index.ts` 镜像类型；保持字段名与后端完全一致。
4. 修改 service 函数签名和页面调用。
5. 如字段影响策略、审批或账本事件，检查状态迁移与账本写入。
6. 更新 `docs/frontend-requirements.md` 对应契约段。
7. 后端测试 + `mvn test`；前端 `pnpm build` + `pnpm test:unit`。

## 金额与标识约定

- 金额在 JSON 中使用字符串，如 `"10.00"`；后端用 `Money` / `BigDecimal`。
- 币种使用 ISO-4217 大写代码。
- `id` 与 `idempotencyKey` 是字符串，不要假设数值类型。
- 时间戳使用 ISO-8601 UTC 字符串，如 `2026-12-11T06:30:14Z`。
- 金额、币种、租户、Agent、商户字段在列表/详情中保持一致。

## 幂等契约

创建支付请求必须包含 `idempotencyKey`。

后端保证重复 key 只产生一次执行；前端必须在提交前生成或复用稳定 key。不要把“生成新 key 后重试”当成幂等重试。

## 端口与代理

- 后端 `application.yml` 监听 `18880`。
- 前端 Vite 开发端口 `3880`，代理 `/v1` 到 `18880`。
- `README.md` 与 smoke 脚本均为 `18880`。

修改接口联调配置时必须明确选择统一端口，并同时更新相关文件；只改其中一处会制造新的漂移。

## 完成前检查

- [ ] 路径、HTTP 方法、请求体、响应体一致。
- [ ] 枚举值在后端、前端、UI 映射、文档中一致。
- [ ] 错误码在后端枚举、HTTP 映射、前端展示中一致。
- [ ] 金额仍是字符串/BigDecimal，没有浮点。
- [ ] mock 接口保持 service 层隔离，不污染真实接口调用。
- [ ] 文档中的“已实现/规划中”状态与实际一致。
- [ ] `mvn test`、`pnpm build`、`pnpm test:unit` 实际执行并记录结果。
