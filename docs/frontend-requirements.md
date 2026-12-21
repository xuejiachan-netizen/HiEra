# 前端需求文档（Frontend SRS）

> 项目：HiEra 前端（Vue 3）｜ 形态：前后端分离的 Web 控制台 + 审批工作台
> 版本：v0.1 ｜ 日期：2026-12-11 ｜ 状态：草案
> 后端契约：[`backend/`](../backend) 的 REST API（`/v1/**`）

---

## 0. 文档说明

### 0.1 目的
本文件独立描述前端的需求、接口契约、页面结构和验收标准。前端可在一个新的会话中单独开发，只需对接后端 REST 契约，无需了解后端的领域实现。

### 0.2 范围
- **包含**：开发者/管理控制台、审批工作台、支付详情与账本轨迹、仪表盘、租户与权限管理。
- **不包含**：真实清算、Agent 推理、策略 DSL 的复杂编辑器（v0.1 先做表单 + 文本编辑）。

### 0.3 术语
与后端 [需求说明书](./requirements-spec.md) 的术语表一致：Mandate、HITL、Ledger、Tenant、x402、AP2 等。

---

## 1. 产品定位

面向租户管理员、开发者、审批人和审计员的单页 Web 应用：

- **管理员**：配置策略、额度、审批人和 API Key。
- **开发者**：查看 Agent、会话和支付记录，调试接入。
- **审批人**：处理待审批支付（通过/拒绝并备注）。
- **审计员**：检索账本、导出证据、校验完整性。

---

## 2. 用户角色与权限矩阵

| 页面/操作 | 管理员 | 开发者 | 审批人 | 审计员 |
| --- | --- | --- | --- | --- |
| 仪表盘 | 读写 | 只读 | 只读 | 只读 |
| 支付列表/详情 | 读写 | 读写 | 只读 | 只读 |
| 审批工作台 | 读写 | - | 读写 | 只读 |
| 策略配置 | 读写 | - | - | 只读 |
| 账本检索/导出 | 读写 | 只读 | 只读 | 读写 |
| 租户/用户/RBAC | 读写 | - | - | - |
| API Key 管理 | 读写 | 只读自身 | - | - |

> v0.1 可用前端 mock 的角色选择器模拟，后端接入 OIDC 后改为真实 JWT 声明。

---

## 3. 技术栈（已选型）

| 类别 | 选型 | 版本基线 |
| --- | --- | --- |
| 框架 | Vue 3（Composition API + `<script setup>`） | 3.5.x |
| 构建 | Vite | 8.x |
| 语言 | TypeScript | 5.9+ |
| 路由 | Vue Router | 5.x |
| 状态 | Pinia（4.x，需同时安装 `@vue/devtools-api` 8.x，ESM-only） | 4.x |
| UI 组件 | Element Plus | 2.x |
| 图表 | ECharts（vue-echarts） | 6.x |
| HTTP | Axios | 1.x |
| 实时 | 原生 WebSocket / SSE | - |
| 表单校验 | VeeValidate + Zod（或 Element Plus 表单规则） | - |
| 日期 | dayjs | - |
| 样式 | UnoCSS 或 Tailwind CSS | - |
| 规范 | ESLint 9 + Prettier + Stylelint | - |
| 测试 | Vitest + Vue Test Utils；Playwright（E2E） | - |
| 包管理 | pnpm | - |

**环境要求**：Node 20.19+ 或 22.12+（Vite 8 要求）。

---

## 4. 后端 REST 契约（前端对接基线）

后端默认 `http://localhost:18880`。所有请求 `Content-Type: application/json`。错误体统一为：

```json
{ "code": "QUOTA_EXCEEDED", "message": "Daily limit would be exceeded" }
```

错误码：`INVALID_REQUEST` · `QUOTA_EXCEEDED` · `MERCHANT_NOT_ALLOWED` · `INVALID_MANDATE` · `DUPLICATE_REQUEST` · `APPROVAL_TIMEOUT` · `PROTOCOL_UNSUPPORTED` · `PAYMENT_FAILED` · `NOT_FOUND`

### 4.1 支付

| 方法 | 路径 | 说明 | 请求体 / 查询 |
| --- | --- | --- | --- |
| POST | `/v1/payments` | 提交支付 | `CreatePaymentRequest` |
| GET | `/v1/payments/{id}` | 支付详情 | - |
| GET | `/v1/payments?idempotencyKey={key}` | 按幂等键查询 | - |
| POST | `/v1/payments/{id}/approve` | 审批通过并执行 | `{ approver, comment }` |
| POST | `/v1/payments/{id}/reject` | 审批拒绝 | `{ approver, comment }` |

`CreatePaymentRequest`：

```json
{
  "tenantId": "demo",
  "agentId": "agent-1",
  "merchant": "api.openai.com",
  "amount": "10.00",
  "currency": "USD",
  "purpose": "LLM inference",
  "idempotencyKey": "uuid-or-client-key",
  "mandateId": "m-1",
  "credential": "x402/demo-payload"
}
```

`PaymentView`（响应）：

```json
{
  "id": "uuid",
  "tenantId": "demo",
  "agentId": "agent-1",
  "merchant": "api.openai.com",
  "amount": "10.00",
  "currency": "USD",
  "purpose": "LLM inference",
  "status": "SUCCEEDED",
  "approvalTaskId": null,
  "protocolReference": "x402-8aacbee",
  "failureReason": null
}
```

支付状态机：`PENDING → DECIDED → (AWAITING_APPROVAL →) EXECUTING → SUCCEEDED | FAILED | REJECTED | EXPIRED`。

### 4.2 审批与账本

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/v1/approvals/pending` | 待审批任务列表 |
| GET | `/v1/ledger/{paymentId}` | 某笔支付的全部账本事件 |
| GET | `/v1/ledger/health` | 账本链完整性 `{ chainIntact: boolean }` |

`ApprovalTask`：

```json
{
  "id": "uuid",
  "paymentId": "uuid",
  "tenantId": "demo",
  "reason": "Amount at or above approval threshold (75.00 USD)",
  "approvers": ["team-finance"],
  "createdAt": "2026-12-11T06:30:14Z",
  "expiresAt": "2026-12-11T08:30:14Z",
  "status": "PENDING"
}
```

`LedgerEvent`：

```json
{
  "sequence": 3,
  "paymentId": "uuid",
  "tenantId": "demo",
  "type": "PAYMENT_SETTLED",
  "occurredAt": "2026-12-11T06:30:14Z",
  "attributes": { "reference": "x402-8aacbee" },
  "previousHash": "…",
  "hash": "…"
}
```

> **接口演进说明**：列表分页、策略 CRUD、租户与用户管理、仪表盘聚合接口尚在后端迭代中。前端 v0.1 先按上述契约开发，并为以下"规划中"接口预留 service 层封装与 mock：
> `GET /v1/payments?page=…`、`GET/PUT /v1/policies`、`GET /v1/tenants`、`GET /v1/users`、`GET /v1/dashboard/metrics`。

---

## 5. 页面需求

### 5.1 布局与导航
- 左侧导航：仪表盘 / 支付 / 审批 / 策略 / 账本 / Agent / 租户与权限 / API Key / 设置。
- 顶栏：租户切换、运行时环境标识（Sandbox/Prod）、角色标识、用户菜单。
- 全局：错误提示（Element Plus Message）、`traceId` 展示、401/403 跳转。

### 5.2 仪表盘（Dashboard）
- 指标卡：今日支付笔数、成功/失败率、月度花费 vs 额度、待审批数。
- 图表：近 7 天支付趋势（ECharts 折线）、按商户 Top N 花费（柱状/饼图）。
- 组件：`MetricCard`、`TrendChart`、`MerchantBreakdown`。
- 数据：`GET /v1/dashboard/metrics`（规划中，先 mock）。

### 5.3 支付列表与详情（Payments）
- 列表：状态筛选、商户/金额/时间过滤、分页；状态用彩色 Tag。
- 详情抽屉/页面：
  - 基本信息（金额、商户、Agent、用途、幂等键）。
  - 状态时间线（Timeline）。
  - 审批任务卡片（若 `AWAITING_APPROVAL`，展示审批人与通过/拒绝按钮）。
  - 账本轨迹（来自 `/v1/ledger/{paymentId}`，展示事件类型、时间、属性、哈希链）。
- 开发调试：内置"创建测试支付"表单（调用 POST `/v1/payments`）。

### 5.4 审批工作台（Approvals）
- 待办列表（`/v1/approvals/pending`），显示金额、商户、理由、剩余时间倒计时。
- 详情弹窗：完整上下文 + 账本摘要 + 通过/拒绝（必填备注）。
- 调用 `/v1/payments/{id}/approve` 或 `/reject`。
- 批量操作（规划中）。

### 5.5 策略配置（Policies）
- 表单：单笔上限、日/月额度、商户白名单（标签输入）、审批阈值、审批人、超时与超时策略。
- 高级：YAML 文本编辑器（带 schema 校验），与表单双向同步（v0.1 先只读展示 + 文本编辑）。
- 变更需"预览 diff → 确认发布"（对应后端 POLICY_CHANGED 审计）。

### 5.6 账本（Ledger）
- 全局检索：按时间、支付 ID、事件类型、租户过滤（后端需新增搜索接口，先 mock）。
- 详情：事件详情、哈希链可视化、完整性校验按钮（`/v1/ledger/health`）。
- 导出：CSV / JSON（规划中）。

### 5.7 Agent 管理（Agents）
- Agent 列表：名称、状态、关联会话数、允许工具。
- 详情：会话列表、工具白名单、最近支付。
- 接口规划中（`GET /v1/agents`），先 mock。

### 5.8 租户与权限（Tenancy & RBAC）
- 租户列表与切换、成员邀请、角色分配（管理员/开发者/审批人/审计员）。
- API Key：创建、轮换、吊销（展示一次明文，之后仅显示前缀）。

### 5.9 设置（Settings）
- 通知渠道（邮件/Webhook/Slack）、显示偏好、语言（中/英）。

---

## 6. 非功能需求

| ID | 类别 | 要求 |
| --- | --- | --- |
| FE-NFR-01 | 性能 | 首屏 LCP < 2.5s（本地网络）；路由懒加载；大列表虚拟滚动 |
| FE-NFR-02 | 可用性 | 加载骨架屏、空状态、错误重试；关键操作二次确认 |
| FE-NFR-03 | 可访问性 | 键盘可操作；对比度符合 WCAG AA |
| FE-NFR-04 | 国际化 | 中文/English，文案集中在 i18n 资源文件 |
| FE-NFR-05 | 安全 | Token 存内存 + 刷新；不记录敏感凭证；金额显示不做浮点运算 |
| FE-NFR-06 | 可维护 | TypeScript strict；组件按领域拆分；统一 service 层 |
| FE-NFR-07 | 实时 | 审批与支付状态可用 SSE/WebSocket 推送（v0.1 先轮询） |
| FE-NFR-08 | 测试 | 核心组件/组合式函数覆盖 ≥ 70%；关键流程有 E2E |
| FE-NFR-09 | 响应式 | 适配 1280px 及以上桌面；平板可用 |

---

## 7. 前端工程结构（建议）

```text
frontend/
├── package.json
├── vite.config.ts
├── tsconfig.json
├── uno.config.ts            # 或 tailwind.config.ts
├── index.html
├── src/
│   ├── main.ts
│   ├── App.vue
│   ├── api/                 # Axios 封装与各领域 service
│   │   ├── http.ts          # 拦截器、错误处理、Idempotency-Key
│   │   ├── payments.ts
│   │   ├── approvals.ts
│   │   └── ledger.ts
│   ├── stores/              # Pinia
│   │   ├── auth.ts
│   │   ├── tenant.ts
│   │   └── payments.ts
│   ├── router/
│   │   └── index.ts
│   ├── views/
│   │   ├── DashboardView.vue
│   │   ├── PaymentsView.vue
│   │   ├── PaymentDetailView.vue
│   │   ├── ApprovalsView.vue
│   │   ├── PoliciesView.vue
│   │   ├── LedgerView.vue
│   │   ├── AgentsView.vue
│   │   ├── TenancyView.vue
│   │   └── SettingsView.vue
│   ├── components/
│   │   ├── layout/          # AppShell、SideNav、TopBar
│   │   ├── payment/         # StatusTag、PaymentTimeline、LedgerTrail
│   │   └── charts/          # MetricCard、TrendChart
│   ├── composables/         # usePolling、useApproval、usePermission
│   ├── types/               # 与后端 DTO 对齐的 TS 类型
│   ├── i18n/
│   └── styles/
└── tests/
    ├── unit/
    └── e2e/
```

---

## 8. 验收标准（v0.1）

1. 可运行 `pnpm dev` 启动，路由与导航完整，支持中英文切换。
2. 支付列表/详情可对接真实后端；创建测试支付后能看到状态与账本轨迹。
3. 审批工作台能列出待办并通过/拒绝，操作后状态与账本同步更新。
4. 账本完整性校验按钮显示后端 `/v1/ledger/health` 结果。
5. 未实现接口以 mock 数据呈现，且统一走 service 层，便于后续替换。
6. TypeScript strict 无错误；核心组件单元测试通过；关键流程有 Playwright 用例。
7. 错误码按后端约定友好展示（如额度超限、商户不允许）。

---

## 9. 里程碑

| 里程碑 | 内容 |
| --- | --- |
| F0 | 脚手架（Vite + Vue3 + TS + Pinia + Router + Element Plus + UnoCSS）与布局 |
| F1 | 支付列表/详情 + 创建测试支付 + 账本轨迹 |
| F2 | 审批工作台（通过/拒绝） |
| F3 | 仪表盘（mock 指标）+ 账本完整性 |
| F4 | 策略配置（表单 + YAML）、租户/RBAC、API Key（mock） |
| F5 | i18n、测试、E2E、体验优化 |

---

## 10. 开放问题（待新会话决策）

1. UI 规范：Element Plus 默认主题还是定制设计？
2. 样式方案：UnoCSS 还是 Tailwind？
3. 是否 v0.1 就接入 OIDC 登录（Keycloak），还是先用角色选择器 mock？
4. 实时刷新：轮询足够，还是一开始就做 SSE？
5. 图表库是否统一用 ECharts，还是引入更轻的库？
