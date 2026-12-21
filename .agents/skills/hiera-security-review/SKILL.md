---
name: hiera-security-review
description: HiEra 安全评审规范。在审查或实现支付、Mandate 授权、签名密钥、鉴权、租户隔离、幂等防重放、Webhook、协议适配、MCP 工具权限、前端凭证处理、部署配置时使用，输出分级风险清单与最小修复方案。
paths:
  - "backend/**"
  - "frontend/**"
  - "deploy/**"
  - "docs/**"
---

# HiEra 安全评审

## 何时使用

- 新增或修改支付、授权、审批、协议适配、MCP 工具网关；
- 涉及密钥、签名、验签、凭证、Token、API Key；
- 涉及鉴权、RBAC、租户隔离、审计；
- 涉及 Webhook、外部商户、PSP 调用；
- 前端处理凭证、展示敏感数据；
- 修改部署、配置、日志；
- 用户明确要求“安全评审”“威胁建模”“安全排查”。

## 第一步：确认评审边界

先写清三件事：

1. **评审对象**：哪次改动、哪个模块、哪个端点。
2. **基线**：以 `docs/requirements-spec.md` 的目标行为 + `backend/`、`frontend/` 当前代码为准。
3. **结论类型**：区分“已知 MVP 缺口”“本次改动引入的风险”“已有实现中的新发现”。

不要把已知缺口当成本次回归，也不要把“测试通过”当成本次安全已修复。

## 核心安全不变量

HiEra 的价值在于“授权 + 审计”，任何改动都不能削弱以下不变量：

| ID | 不变量 | 违反后果 |
| --- | --- | --- |
| SI-1 | 任何支付金额必须落在 Mandate 允许的金额与商户范围内 | 越权支付 |
| SI-2 | 金额全程 `BigDecimal` / 字符串，禁止浮点 | 金额篡改、舍入错误 |
| SI-3 | 同一幂等键只能执行一次 | 重复扣款 |
| SI-4 | 超过阈值的支付必须经人工审批，且审批人不能是发起者 | 自批自付 |
| SI-5 | 所有跨租户查询强制带 tenant 条件 | 数据越权 |
| SI-6 | 账本事件只追加，任何状态变化都有对应事件 | 审计断链 |
| SI-7 | 密钥、凭证、Token 不进入代码、日志、前端持久化 | 凭证泄露 |
| SI-8 | Mandate 签名载荷必须规范化，篡改必验签失败 | 伪造授权 |
| SI-9 | Agent 只能调用被授权的工具 | 工具越权 |
| SI-10 | 协议适配器必须校验凭证来源与有效期，防重放 | 支付重放 |

细节与攻击场景见 [references/threat-model.md](references/threat-model.md)。

## 评审流程

1. **画数据流**：入口（REST、x402 402、MCP、Webhook）→ 处理 → 存储 → 出口（PSP、账本、通知）。
2. **列资产**：资金执行权、签名私钥、PSP 凭证、账本、租户数据、API Key。
3. **对照不变量**：逐条检查 SI-1 ~ SI-10，记录证据（文件:行、请求样例、事件）。
4. **跑自动检查**：见“工具”一节。
5. **分级**：按下方严重度标准标注。
6. **给最小修复**：修复方案要能落到具体模块，并说明需要的测试。
7. **复核现状**：确认文档中的“已实现/规划中”与实际一致。

## 严重度标准

| 级别 | 判定 | 示例 |
| --- | --- | --- |
| Critical | 可导致资金越权或私钥泄露 | 伪造 Mandate 通过、私钥写入配置 |
| High | 可导致重复扣款、租户越权、审计可绕过 | 幂等失效、跨租户读、账本事件缺失 |
| Medium | 需要前置条件或影响有限 | 商户匹配可被大小写/通配绕过 |
| Low | 加固、信息暴露、纵深防御 | 错误信息含内部路径、日志过多 |

## 工具

可用（真实存在）：

```bash
# 密钥/凭证模式扫描
.agents/skills/hiera-security-review/scripts/scan-secrets.sh

# 金额与浮点风险扫描（Java double/float、前端 toFixed/Number 金额运算）
.agents/skills/hiera-security-review/scripts/scan-money-risks.sh

# 后端测试（含账本防篡改、Mandate 验签）
cd backend && mvn test

# 端到端主流程
cd backend && ./scripts/smoke-test.sh
```

不可用或不可信（不要声称已运行）：

- 依赖扫描 / SBOM：尚未配置；
- OWASP ZAP、Semgrep：尚未配置；
- 前端 `pnpm lint`、`pnpm test:e2e`：脚本存在但依赖缺失。

## 当前实现的安全现状（务必如实描述）

这些是已知缺口，不是本次改动已修复的内容：

- **Mandate 未在提交阶段验签**：`submit` 只写 `MANDATE_VERIFIED` 账本事件；AP2 执行时才调用 `MandateVerifier`，且 `MandateStore` 当前为空。
- **无服务端鉴权**：没有 Spring Security / RBAC / 租户强制隔离；前端角色是 mock。
- **存储为内存**：`PaymentRepository`、`InMemoryLedger`、`ApprovalService`、`SessionManager` 重启即丢失，非生产不可篡改账本。
- **密钥在内存生成**：`MandateSigner.generate()` 使用进程内 Ed25519 密钥，不是 KMS/HSM。
- **日/月额度不可信**：Controller 传入零累计值。
- **审批超时未调度**：`expireOverdue()` 没有定时器。
- **协议为模拟结算**：未接真实 PSP、未接真实链上结算。

评审报告必须区分“已修复”和“仍存在的缺口”。

## 前端安全要点

- 凭证只存内存，不进 `localStorage` / `sessionStorage`。
- 错误提示不得回显完整 Token、支付载荷或私钥。
- 权限按钮（`canApprove` 等）只是展示控制，不能当作服务端授权。
- 金额只做展示，不在前端做 `Number()` / `toFixed()` 金额运算。
- 商户、用途等字段渲染用文本插值，禁止 `v-html`。

## 输出格式

```markdown
## 安全评审：<对象>

### 范围与基线
- 改动：...
- 涉及模块：...
- 依据：docs/... + backend/... + frontend/...

### 风险清单
| ID | 级别 | 不变量 | 位置 | 证据 | 影响 | 修复 |
| --- | --- | --- | --- | --- | --- | --- |
| SEC-1 | High | SI-3 | ... | ... | ... | ... |

### 已运行的检查
- scan-secrets.sh：通过 / 命中 N 处
- mvn test：通过 / 失败（原因）
- smoke-test.sh：通过 / 未运行（原因）

### 仍存在的已知缺口
- ...

### 建议的后续项
- ...
```

完整检查项见 [references/checklist.md](references/checklist.md)，修复示例见 [references/examples.md](references/examples.md)。

## 完成前检查

- [ ] 已确认评审范围与基线。
- [ ] 已逐条对照 SI-1 ~ SI-10。
- [ ] 风险已分级并有证据（文件/行、请求、事件）。
- [ ] 已运行可用的自动检查并记录真实结果。
- [ ] 已区分“已知缺口”“新风险”“新发现”。
- [ ] 修复方案落到具体模块，并说明需补的测试。
- [ ] 未声称未运行的安全工具已通过。
