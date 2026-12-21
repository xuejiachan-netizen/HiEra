---
name: hiera-backend-feature
description: HiEra 后端功能开发规范。在新增或修改 Java 领域模型、策略、协议适配、审批、编排、REST Controller、DTO、Spring 装配时使用，确保模块边界和支付流程顺序正确。
paths:
  - "backend/**"
---

# HiEra 后端功能开发

## 何时使用

新增或修改 `backend/` 中的领域模型、服务、编排流程、REST API、配置装配、测试时使用。

## 第一步：定位改动层

先判断任务属于哪一层：

- 值与领域规则：`hiera-common`、`hiera-mandate`、`hiera-policy-engine`
- 审计事件：`hiera-ledger`
- 协议插件：`hiera-protocol-spi`、`hiera-protocol-x402`、`hiera-protocol-ap2`
- Agent/工具：`hiera-agent-runtime`
- 审批：`hiera-approval`
- 支付主流程：`hiera-orchestrator`
- HTTP/装配：`hiera-api`
- 启动与配置：`hiera-app`

保持依赖方向：`common → 领域 → orchestrator → api → app`。不要让领域模块依赖 Controller、Spring Web 或具体基础设施。

## 领域模型规则

- 优先使用 Java `record` 表达不可变领域对象。
- 集合字段在构造器中用 `Set.copyOf`、`List.copyOf`、`Map.copyOf` 防御性复制。
- 金额使用 `com.hiera.common.model.Money`，底层 `BigDecimal` + ISO-4217；不要引入 `double`。
- 状态迁移优先做成返回新对象的方法，如 `withStatus`、`awaitingApproval`、`succeeded`、`failed`。
- 业务失败抛 `HieraException(ErrorCode, message)`，不要直接抛通用异常承载业务码。

## 支付编排顺序

修改 `PaymentOrchestrator` 时保持这一主链路：

1. 幂等键检查；
2. 保存初始支付状态；
3. 写 `MANDATE_VERIFIED` 账本事件；
4. 策略评估；
5. 写 `POLICY_EVALUATED` 账本事件；
6. 按 `DENY` / `REQUIRE_APPROVAL` / `ALLOW` 分派；
7. `ALLOW` 分支通过 `ProtocolRegistry.resolve(context).execute(context)` 执行；
8. 成功写 `PAYMENT_SETTLED`，失败写 `PAYMENT_FAILED`。

审批分支必须保证：
- 创建 `ApprovalTask`；
- 通过 `ApprovalService` 入队；
- 审批通过后写 `APPROVED` 事件再执行；
- 拒绝/超时状态与账本事件保持一致。

## 策略引擎规则

`PolicyEvaluator` 当前判断顺序就是优先级：

1. 商户白名单；
2. 单笔金额；
3. 日累计；
4. 月累计；
5. 审批阈值。

注意：`PaymentController` 当前把 `spentToday` 与 `spentThisMonth` 传成零值；上线日/月累计额度前必须补真实累计来源，不能把“测试通过”视为额度已生效。

新增策略维度时：
- 先扩展 `Policy` 与 `Decision` 领域模型；
- 在 `PolicyEvaluator` 中明确拒绝原因；
- 确保对应事件进入账本；
- 如前端需要展示或配置，按 `hiera-contract-sync` 同步 DTO 与类型。

## 新增协议适配器

新增协议模块时：

1. 建立 `hiera-protocol-<name>` Maven 模块；
2. 实现 `PaymentProtocol`，明确 `supports()` 的识别规则与 `execute()` 的结果；
3. 在 `HieraConfiguration` 或 `META-INF/services` 中注册；当前运行配置走显式注册，ServiceLoader 资源尚不存在；
4. 在 `hiera-api` 依赖该模块；不要反向依赖 API；
5. 增加单元测试，覆盖支持/不支持、成功/失败路径；
6. 检查 `ProtocolRegistry.resolve()` 的“第一个匹配”行为，避免两个插件识别规则重叠。

x402 当前识别 `x402/` 前缀，AP2 当前识别 `ap2/` 前缀。

## REST API 与 DTO

新增或修改端点时：

- Controller 只做 DTO ↔ 领域对象转换和调用，不写业务规则；
- DTO 放在 `com.hiera.api.dto`；
- 错误码使用 `ErrorCode` 中已有枚举，必要时同步前端错误码列表；
- `ApiExceptionHandler` 负责把领域异常映射为 HTTP 状态和 `{code,message}`；
- 不要返回领域对象内部的敏感字段或可变集合。

当前已实现端点：

- `POST /v1/payments`
- `GET /v1/payments/{id}`
- `GET /v1/payments?idempotencyKey=`
- `POST /v1/payments/{id}/approve`
- `POST /v1/payments/{id}/reject`
- `GET /v1/approvals/pending`
- `GET /v1/ledger/{paymentId}`
- `GET /v1/ledger/health`

## 装配与配置

依赖注入使用构造器注入。`HieraConfiguration` 是当前 Bean 装配中心；替换内存实现时优先替换接口实现，而不是改调用方。

演示策略当前硬编码在 `PolicyConfiguration`：单笔 100 USD、日 1000、月 10000、审批阈值 50、审批人 `team-finance`、超时 7200 秒。

## 已知陷阱

不要把这些现状误判为本次任务已修复：

- Submit 写 `MANDATE_VERIFIED` 但没有实际验签。
- AP2 的 MandateStore 为空。
- 审批超时方法存在但没有定时调度。
- 所有 Repository/账本/队列都是进程内内存。
- 后端没有认证鉴权与租户强制隔离。
- 实际端口是 18880（前端开发端口 3880），不要写死 8080。

## 完成前检查

- [ ] 依赖方向没有被破坏。
- [ ] 金额、集合、异常类型符合约定。
- [ ] 支付状态迁移与账本事件一致。
- [ ] 新增错误码已同步 `ApiExceptionHandler` 与前端。
- [ ] 单元测试覆盖核心分支。
- [ ] 运行 `cd backend && mvn test`。
- [ ] 涉及主流程时运行 `cd backend && ./scripts/smoke-test.sh`。
