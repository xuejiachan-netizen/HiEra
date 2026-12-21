---
name: hiera-policy-mandate
description: HiEra 授权与策略开发规范。在修改 Mandate 模型/签名/验签、商户规则、额度、审批阈值、PolicyEvaluator、策略 YAML 或策略配置页面时使用。
---

# HiEra 授权与策略

## 何时使用

- 修改 Mandate 模型、签名或验签；
- 修改商户白名单/拒绝逻辑；
- 修改单笔、日、月预算；
- 修改审批阈值与审批人；
- 修改 `Policy` / `Decision` / `PolicyEvaluator`；
- 修改 `PolicyConfiguration` 或前端策略表单/YAML；
- 排查合法支付被拒或超金额未审批。

## 领域边界

- Mandate 领域在 `hiera-mandate`，不要依赖 Spring Web。
- 策略领域在 `hiera-policy-engine`，决策只依赖领域输入。
- 编排在 `hiera-orchestrator`，负责把策略结果转成支付状态与账本事件。
- API 与装配在 `hiera-api`。

## Mandate 规则

Mandate 表达：谁授权、授权什么、金额上限、商户范围、有效期。

现有能力：

- `Mandate.canonicalPayload()` 生成稳定签名载荷；
- `MandateSigner` 使用 Ed25519；
- `MandateVerifier` 验签；
- `MerchantPattern` 做商户匹配；
- `Mandate.isValidAt()` 检查有效期；
- `Mandate.allows(merchant, amount)` 检查商户与金额。

必须区分两件事：

1. 账本中的 `MANDATE_VERIFIED` 事件；
2. 真正执行验签。

当前提交阶段写事件但没有验签；AP2 协议执行时才验签，且当前 MandateStore 为空。新增安全逻辑时明确修复了哪一处，不要假设另一处已存在。

签名相关要求：

- 签名载荷必须规范化，字段顺序和格式稳定。
- 篡改 Mandate 必须验签失败。
- 私钥不能写入代码、配置或日志。
- 当前密钥内存生成，不是 KMS/HSM；描述安全能力时要准确。

## 策略评估规则

`PolicyEvaluator.evaluate()` 当前顺序即优先级：

1. 商户白名单；
2. 单笔金额；
3. 日累计；
4. 月累计；
5. 审批阈值。

结果：`ALLOW`、`DENY`、`REQUIRE_APPROVAL`。决策原因必须足够具体，能直接展示给前端和写入账本。

硬编码演示策略：`PolicyConfiguration`

- 单笔上限 100 USD；
- 日 1000 USD；
- 月 10000 USD；
- 审批阈值 50 USD；
- 审批人 `team-finance`；
- 超时 7200 秒。

不要把这些值误认为产品默认配置。

## 日/月额度已知缺口

Controller 当前调用策略评估时传入的 `spentToday`、`spentThisMonth` 都是零值。

因此：

- 单笔限额可生效；
- 商户白名单可生效；
- 审批阈值可生效；
- 日/月累计目前不能视为真实生效。

实现累计额度前必须定义：

- 数据来源；
- 时间窗口与租户边界；
- 并发下如何更新；
- 失败支付是否计入；
- 审批中支付是否占用额度；
- 幂等重放是否重复累计。

## 策略 DSL / YAML

需求文档要求 YAML/JSON 策略 DSL 与实时生效，但当前后端没有策略 CRUD，前端策略页只是 mock 表单 + YAML 文本，保存只提示“接口尚未接入”。

新增策略字段时同步：

1. `Policy` record；
2. `PolicyEvaluator` 判断逻辑；
3. 决策原因与账本 attributes；
4. `PolicyConfiguration` 默认值；
5. 前端 `PoliciesView.vue` 表单与 YAML；
6. 契约文档；
7. 单元测试。

不要把前端 YAML 编辑成功等同于策略已发布。

## 审批阈值与 HITL

金额达到阈值时策略返回 `REQUIRE_APPROVAL`，编排创建 `ApprovalTask`。

审批相关：

- 审批人列表必须来自策略或真实 RBAC；当前只是字符串列表。
- 审批备注应可审计。
- 审批通过后才执行支付；不能在进入审批时执行。
- 超时策略存在需求，但 `expireOverdue()` 当前没有调度。

## 测试要求

修改 Mandate 或策略时至少覆盖：

- 合法路径允许；
- 金额超限拒绝；
- 非白名单商户拒绝；
- 超阈值进入审批；
- 重复 idempotencyKey 不重复执行；
- 篡改 Mandate 验签失败；
- 边界值（等于阈值/上限）。

运行：

```bash
cd backend && mvn test
```

主流程变更后运行：

```bash
cd backend && ./scripts/smoke-test.sh
```

## 输出要求

说明：

- 修改了哪个决策分支；
- 决策原因文案；
- 是否写账本；
- 是否同步前端展示；
- 是否仍属于 mock/演示配置；
- 已知安全缺口是否仍然存在。
