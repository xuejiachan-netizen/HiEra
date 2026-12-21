---
name: hiera-test-verify
description: HiEra 测试与验收规范。在完成功能、修复缺陷、准备提交、 smoke 测试、单元测试、E2E、覆盖率或前端构建验证时使用，明确哪些命令真实可用。
---

# HiEra 测试与验收

## 何时使用

- 完成任何后端或前端改动后；
- 新增或修改测试用例；
- 运行 smoke；
- 声称“已验证”“测试通过”之前；
- 处理 lint、E2E、覆盖率、构建失败。

## 当前可用命令

后端：

```bash
cd backend && mvn test
cd backend && ./scripts/smoke-test.sh
```

前端：

```bash
cd frontend && pnpm install
cd frontend && pnpm build
cd frontend && pnpm test:unit
```

环境：

- JDK 25；
- Maven 3.9+；
- Node 20.19+ 或 22.12+；
- pnpm 10.18.3。

## 当前不可用或不可信命令

- `cd frontend && pnpm lint`：脚本存在，但没有 ESLint 依赖和配置。
- `cd frontend && pnpm test:e2e`：脚本存在，但没有 `@playwright/test` 与 Playwright 配置。
- “日/月额度已验证”：Controller 当前传零累计值，不能据此声称额度生效。
- “Mandate 已验签”：提交阶段写账本事件但没有验签；AP2 MandateStore 当前为空。
- “账本持久化”：当前是内存实现，重启丢失。
- “鉴权通过”：后端没有 Spring Security，前端角色只是 mock。

## 后端测试要求

现有测试覆盖：

- 账本链完整性与篡改检测；
- Mandate 签名往返与篡改；
- 编排成功、审批后执行、商户拒绝、日限额、幂等重复。

新增逻辑至少覆盖：

- 成功路径；
- 失败路径；
- 边界值；
- 状态迁移；
- 账本事件；
- 幂等/并发（若相关）。

测试风格：

- JUnit 5 + AssertJ；
- 时间相关测试注入固定 `Clock`；
- 不要依赖真实网络或真实时钟。

## 前端测试要求

现有测试只有：

- `StatusTag.spec.ts`：状态标签映射与未知状态回退；
- `http.spec.ts`：幂等键生成。

新增测试优先覆盖：

- 状态/事件类型映射；
- API service 请求参数与错误处理；
- store actions/getters；
- 支付创建与审批关键交互；
- 错误、空、加载状态。

`pnpm build` 包含 `vue-tsc -b`，是 TypeScript strict 的实际校验入口。

## Smoke 验证

`backend/scripts/smoke-test.sh` 当前覆盖：

- 自动结算路径；
- 超阈值进入审批并执行；
- 非白名单拒绝；
- 待审批列表；
- 账本链完整性。

它使用 18880 端口。若失败，先检查：

- 18880 是否被占用；
- JDK 是否为 25；
- jar 是否存在；
- 端口配置是否被改；
- curl/jq 是否可用。

## 验收报告格式

完成后报告：

1. 改了什么；
2. 跑了哪些命令；
3. 每条命令的实际结果（成功/失败）；
4. 失败原因与下一步；
5. 哪些验证因缺失工具不可用；
6. 已知 MVP 缺口是否仍存在。

不要只写“测试通过”。必须区分实际运行通过、静态检查通过、未运行、工具不可用。
