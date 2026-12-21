# 安全修复示例

以下示例说明“问题 → 最小修复 → 测试”的写法。示例代码是方案示意，落地时以现有模块接口为准。

## 示例 1：提交阶段校验 Mandate

**问题**：`submit` 写 `MANDATE_VERIFIED` 但没有验签。

**最小修复**（`hiera-orchestrator` + `hiera-mandate`）：

```java
// 在策略评估之前
Mandate mandate = mandateStore.find(request.mandateId())
        .orElseThrow(() -> new HieraException(ErrorCode.INVALID_MANDATE, "Unknown mandate"));
MandateVerifier.verify(mandate, request.mandateSignature(), signer,
        request.merchant(), request.amount(), clock.instant());
ledger.append(request.id(), request.tenantId(), LedgerEventType.MANDATE_VERIFIED,
        Map.of("mandateId", mandate.id()));
```

**测试**：
- 篡改金额 → `INVALID_MANDATE`；
- 过期 Mandate → `INVALID_MANDATE`；
- 商户不在范围 → `MERCHANT_NOT_ALLOWED`；
- 合法 → 进入策略评估。

## 示例 2：防止自批自付

**问题**：审批人可以是发起者。

**最小修复**（`hiera-approval` / `hiera-orchestrator`）：

```java
public ApprovalTask approve(String id, String by, String comment) {
    ApprovalTask task = requirePending(id);
    if (task.requestedBy().equals(by)) {
        throw new HieraException(ErrorCode.INVALID_REQUEST, "Approver must differ from requester");
    }
    return decide(id, ApprovalTask.Status.APPROVED, by, comment);
}
```

**测试**：发起者审批 → 拒绝；其他审批人 → 通过。

## 示例 3：并发幂等

**问题**：并发同键请求可能都通过检查。

**最小修复**：数据库唯一索引 + 捕获冲突。

```sql
CREATE UNIQUE INDEX ux_payment_idempotency ON payment_request (tenant_id, idempotency_key);
```

```java
try {
    return repository.insert(request);
} catch (DuplicateKeyException e) {
    return repository.findByIdempotencyKey(request.idempotencyKey()).orElseThrow();
}
```

**测试**：N 个线程同键提交，只有一个执行。

## 示例 4：商户匹配加固

**问题**：通配匹配可能被大小写或特殊字符绕过。

**最小修复**：

```java
public static boolean matches(String pattern, String merchant) {
    String normalized = merchant.trim().toLowerCase(Locale.ROOT);
    if (pattern.equals("*")) return true;
    if (!pattern.contains("*")) {
        return pattern.toLowerCase(Locale.ROOT).equals(normalized);
    }
    String regex = "^" + Pattern.quote(pattern.toLowerCase(Locale.ROOT))
            .replace("\\*", ".*") + "$";
    return normalized.matches(regex);
}
```

**测试**：`*.example.com` 命中 `api.example.com`，不命中 `evil-example.com`、`api.example.com.evil.io`。

## 示例 5：日志脱敏

**问题**：请求体整体打印。

**最小修复**：

```java
log.info("payment submitted id={} tenant={} amount={} merchant={}",
        request.id(), request.tenantId(), request.amount(), request.merchant());
// 不打印 credential / token / 完整 payload
```

**测试**：日志断言不含 `credential` 值。

## 报告写法

```markdown
| ID | 级别 | 不变量 | 位置 | 证据 | 修复 | 测试 |
| --- | --- | --- | --- | --- | --- | --- |
| SEC-1 | High | SI-1 | PaymentOrchestrator.submit | 未调用 MandateVerifier | 提交前验签 | 4 个用例 |
```
