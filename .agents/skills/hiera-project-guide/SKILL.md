---
name: hiera-project-guide
description: HiEra 项目总览与硬约束。在修改、审查或排查 HiEra 的后端、前端、部署、文档时自动使用，用于快速确定模块边界、事实来源、技术栈、端口差异和 MVP 现状。
paths:
  - "backend/**"
  - "frontend/**"
  - "docs/**"
  - "deploy/**"
  - "README.md"
  - "pom.xml"
---

# HiEra 项目指南

## 目的

让任何会话在处理 HiEra 任务时先对齐项目结构、产品边界和已有实现状态，避免在错误的脚手架或错误的抽象层上修改代码。

## 事实来源顺序

1. **目标行为**：以 `docs/requirements-spec.md`、`docs/frontend-requirements.md`、`docs/tech-stack.md` 为准。
2. **当前实现**：以 `backend/` 与 `frontend/` 的实际源码为准。
3. **冲突处理**：先明确指出文档与代码不一致，不要静默选择一边；若用户未决定，先按更小的、可回退的方案推进。

## 产品边界

HiEra 是“Agent 支付的授权与审计中枢”，负责协议翻译、Mandate 授权校验、策略决策、HITL 审批和审计账本。

不要擅自把系统扩展成：
- 资金托管或真实清算；
- 持牌支付机构能力；
- Agent 推理/训练系统；
- 完整 ERP/财务系统。

真实 PSP 当前没有接入；x402 与 AP2 都是模拟结算适配。

## 仓库布局

优先在以下范围内工作：

- `backend/`：Java 25 + Spring Boot 多模块后端，包名 `com.hiera`。
- `frontend/`：Vue 3 + Vite + TypeScript 控制台。
- `docs/`：需求、技术选型与 REST 契约。
- `deploy/compose/`：本地中间件定义。

仓库根目录另有 `src/` 与根 `pom.xml`，包名是 `com.xuanjia.hiera`，属于游离脚手架；除非用户明确要求，不要修改它，也不要把新功能写进去。

## 后端依赖方向

模块依赖应保持：

`hiera-common` → 领域模块 → `hiera-orchestrator` → `hiera-api` → `hiera-app`

领域模块包括 `hiera-mandate`、`hiera-ledger`、`hiera-policy-engine`、`hiera-protocol-spi`、协议实现、`hiera-agent-runtime`、`hiera-approval`。

禁止：
- 领域模块反向依赖 `hiera-api` 或 `hiera-app`；
- `orchestrator` 依赖 Spring MVC DTO；
- 在 Controller 中写业务决策；
- 在基础设施未确认前把领域对象直接绑定数据库表。

## 前端结构

前端采用：

- Vue 3 `<script setup lang="ts">` + TypeScript strict；
- Vue Router 懒加载路由；
- Pinia store；
- 统一 Axios 实例在 `frontend/src/api/http.ts`；
- DTO 类型集中在 `frontend/src/types/index.ts`；
- API service 按领域放在 `frontend/src/api/`；
- Element Plus 中文界面 + UnoCSS + scoped CSS；
- Vitest 单元测试在 `frontend/tests/unit/`。

视图不应直接散落 `axios` 调用；新增接口先补类型，再补 service，再接页面。

## 不可协商的约定

- 金额使用 `BigDecimal`（Java）或字符串（TypeScript 传输/展示），禁止浮点金额运算。
- 领域对象优先 `record`，构造时做防御性复制。
- 后端错误统一为 `{ "code": "...", "message": "..." }`，使用 `HieraException(ErrorCode, message)`。
- 支付幂等键必须进入编排流程；重复请求不能产生第二次执行。
- 前端 API 错误由统一拦截器展示，不在每个页面重复组装错误文案。
- UI 默认中文；后端契约中的英文枚举保留原值，只翻译展示标签。
- 不要提交密钥、Token、真实凭证或生产配置到仓库。

## 当前 MVP 状态

当前是可联调骨架，不是生产就绪系统。重要缺口：

- `PaymentRepository`、`ApprovalService`、`InMemoryLedger`、`SessionManager` 均为内存实现，重启即丢失。
- 后端没有 Spring Security / RBAC / 租户强制隔离。
- `GET/PUT /v1/policies`、`/v1/agents`、仪表盘指标、租户/用户管理尚未实现。
- 仪表盘指标、Agent、策略、租户/EKey、设置页存在 mock。
- Submit 时账本写了 `MANDATE_VERIFIED`，但没有真正验签 Mandate。
- `spentToday`、`spentThisMonth` 当前在 Controller 传零值，日/月累计额度尚不可信任。
- 审批超时逻辑存在但未调度。
- AP2 的 `MandateStore` 当前为空。
- 前端 `pnpm lint` 与 `pnpm test:e2e` 的脚本存在，但依赖/配置尚未补齐。

## 端口

- 后端 `application.yml` 监听 **18880**。
- 前端 Vite 开发端口 **3880**，代理 `/v1` 到 **18880**。
- `backend/scripts/smoke-test.sh` 使用 **18880**。

处理端口问题时先确认用户要修哪一边；不要只改文档。

## 常用验证命令

```bash
cd backend && mvn test
cd backend && ./scripts/smoke-test.sh
cd frontend && pnpm install && pnpm build
cd frontend && pnpm test:unit
```

## 工作手法

1. 先用本 Skill 判断涉及哪些模块与文档。
2. 阅读对应源码后再改；不要基于文档想象实现。
3. 只做与任务相关的最小改动。
4. 若发现已知 MVP 缺口，明确说明“现状缺口”与“本次改动范围”的区别。
5. 完成后运行对应验证命令，并报告实际执行结果；若命令无法运行，说明原因。
