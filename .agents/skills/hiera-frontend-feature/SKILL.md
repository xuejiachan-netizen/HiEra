---
name: hiera-frontend-feature
description: HiEra 前端功能开发规范。在新增或修改 Vue 页面、组件、路由、Pinia store、API service、TypeScript 类型、Element Plus UI 时使用，保持前端结构与后端 REST 契约一致。
paths:
  - "frontend/**"
  - "docs/frontend-requirements.md"
---

# HiEra 前端功能开发

## 何时使用

新增或修改 `frontend/src/**`、`frontend/tests/**`、`frontend/package.json` 以及前端页面需求实现时使用。

## 技术栈边界

当前栈：Vue 3、Vite 8、TypeScript strict、Vue Router 5、Pinia 4、Element Plus 2、UnoCSS、Axios、ECharts、dayjs、Vitest。

环境要求：Node 20.19+ 或 22.12+，pnpm 10.18.3。

不要在没有用户确认时更换 UI 框架、样式方案或图表库。当前 UI 事实是 Element Plus + 少量 UnoCSS + 大量 scoped CSS，而不是纯原子 CSS。

## 标准开发顺序

1. 明确对接的是真实接口还是 mock。
2. 在 `frontend/src/types/index.ts` 增加或调整 TypeScript 类型。
3. 在 `frontend/src/api/` 增加 service；所有 HTTP 调用走 `api/http.ts` 的 Axios 实例。
4. 如需共享状态，在 `frontend/src/stores/` 增加 Pinia store。
5. 在 `src/router/index.ts` 注册懒加载路由和 `meta.title`。
6. 在 `src/views/` 实现页面，可复用组件放入 `src/components/<domain>/`。
7. 补 Vitest 单元测试。
8. 运行 `pnpm build` 与 `pnpm test:unit`。

## 组件与页面规则

- 使用 `<script setup lang="ts">`，模板在上，scoped CSS 在下。
- 组件文件名用 PascalCase；目录按领域划分，如 `layout/`、`payment/`、`charts/`。
- 复用 Element Plus 组件，优先 `el-table`、`el-drawer`、`el-form`、`el-descriptions`、`el-timeline`、`el-alert`、`el-empty`。
- UI 文案使用中文；后端枚举值保持原样，在映射表中翻译展示标签。
- 状态标签统一放 `components/payment/StatusTag.vue` 的映射中扩展，不要在多个视图写 `v-if` enum。
- 账本事件类型展示统一放 `components/payment/LedgerTrail.vue` 的映射中扩展。
- 金额只按字符串传输和展示，前端不做浮点计算或 `toFixed` 金额转换。
- 日期用 dayjs；后端时间是 UTC ISO 字符串，展示时明确时区含义。

## API 与类型

- 不要从视图直接 `import axios`；新增 `xxxApi` 对象或函数放在 `src/api/`。
- 后端统一错误体 `{ code, message }` 已由 `http.ts` 拦截并展示，页面只处理业务分支。
- 已知错误码：`INVALID_REQUEST`、`QUOTA_EXCEEDED`、`MERCHANT_NOT_ALLOWED`、`INVALID_MANDATE`、`DUPLICATE_REQUEST`、`APPROVAL_TIMEOUT`、`PROTOCOL_UNSUPPORTED`、`PAYMENT_FAILED`、`NOT_FOUND`。
- 新增枚举时必须同时检查后端 Java enum、`src/types/index.ts` 与展示映射。
- 幂等键通过 `newIdempotencyKey()` 生成；创建支付时必须携带。

## 权限与租户

当前没有 OIDC，角色由 `stores/auth.ts` 在前端模拟。

- 权限判断只使用 store getters：`canApprove`、`canConfigure`、`canAudit`。
- 不要在组件里硬编码角色字符串判断。
- 后端目前没有真实鉴权；不要因为按钮被禁用就认为服务端已安全。
- 租户切换也由前端 mock；接入真实 API 前保持这个事实可见。

## Mock 规则

以下页面/数据当前是 mock：仪表盘指标、策略配置、Agent 列表、租户与用户、API Key、设置。

实现 mock 时：

- service 层保留清晰函数签名，便于后续换成真实接口；
- 页面用 `el-alert` 或明显文案说明“接口尚未接入”；
- 不要伪造成功后的持久化语义；
- 不要为了让 UI 好看而绕过类型定义。

真实接口已覆盖支付创建/详情、幂等查询、审批通过/拒绝、待审批列表、账本事件与账本健康检查。

## 路由与布局

- 所有业务路由挂在 `AppShell.vue` 下，保持左侧导航 + 顶栏 + 内容区。
- 新页面必须在 `SideNav.vue` 增加导航项，并让 `isActive()` 对详情页也能正确高亮父级。
- `meta.title` 必填，因为 `router.afterEach` 会用它设置 `document.title`。
- 未实现页面不要空着；至少给出明确状态说明。

## 测试与验证

当前只有 `StatusTag.spec.ts` 与 `http.spec.ts`。新增核心组件、composable 或 service 时应补单测。

```bash
cd frontend
pnpm install
pnpm build
pnpm test:unit
```

注意：
- `pnpm lint` 脚本存在，但仓库没有 ESLint 依赖与配置，当前不可依赖。
- `pnpm test:e2e` 脚本存在，但没有 `@playwright/test` 与配置，当前不可依赖。
- 不要声称 lint 或 E2E 已通过，除非实际补齐并运行。

## 完成前检查

- [ ] TS strict 类型检查通过。
- [ ] 类型、service、页面三层职责清晰。
- [ ] 中文 UI、未知枚举回退、加载/空/错误状态已处理。
- [ ] 金额未使用浮点运算。
- [ ] 权限按钮通过 auth store 控制。
- [ ] mock 状态对用户可见。
- [ ] 运行 `pnpm build` 和 `pnpm test:unit`。
