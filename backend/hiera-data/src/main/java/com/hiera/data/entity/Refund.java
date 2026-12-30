package com.hiera.data.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.Instant;

/** MyBatis-Plus entity mapped to {@code refunds}. */
@TableName("refunds")
public class Refund {

    @TableId("id")
    private String id;

    @TableField("after_sale_id")
    private String afterSaleId;

    @TableField("payment_id")
    private String paymentId;

    @TableField
    private BigDecimal amount;

    @TableField
    private String currency;

    @TableField
    private String status;

    @TableField("external_ref")
    private String externalRef;

    @TableField("provider_scope")
    private String providerScope;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("attempt_count")
    private Integer attemptCount;

    @TableField("deadline_at")
    private Instant deadlineAt;

    @TableField("next_poll_at")
    private Instant nextPollAt;

    @TableField("last_error")
    private String lastError;

    @TableField("account_scope")
    private String accountScope;

    @TableField("created_at")
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getAfterSaleId() { return afterSaleId; }
    public void setAfterSaleId(String afterSaleId) { this.afterSaleId = afterSaleId; }
    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getExternalRef() { return externalRef; }
    public void setExternalRef(String externalRef) { this.externalRef = externalRef; }
    public String getProviderScope() { return providerScope; }
    public void setProviderScope(String providerScope) { this.providerScope = providerScope; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public Integer getAttemptCount() { return attemptCount; }
    public void setAttemptCount(Integer attemptCount) { this.attemptCount = attemptCount; }
    public Instant getDeadlineAt() { return deadlineAt; }
    public void setDeadlineAt(Instant deadlineAt) { this.deadlineAt = deadlineAt; }
    public Instant getNextPollAt() { return nextPollAt; }
    public void setNextPollAt(Instant nextPollAt) { this.nextPollAt = nextPollAt; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public String getAccountScope() { return accountScope; }
    public void setAccountScope(String accountScope) { this.accountScope = accountScope; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
