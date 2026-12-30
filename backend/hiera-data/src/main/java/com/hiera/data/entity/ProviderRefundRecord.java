package com.hiera.data.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.Instant;

/** Provider-side authoritative refund record (Q01 query source). */
@TableName("provider_refund_records")
public class ProviderRefundRecord {

    @TableField("provider_scope")
    private String providerScope;

    @TableField("idempotency_key")
    private String idempotencyKey;

    @TableField("provider_refund_id")
    private String providerRefundId;

    @TableField("order_id")
    private String orderId;

    @TableField("payment_id")
    private String paymentId;

    @TableField("operation_id")
    private String operationId;

    @TableField("account_id")
    private String accountId;

    @TableField
    private BigDecimal amount;

    @TableField
    private String currency;

    @TableField
    private String status;

    @TableField("visible_at")
    private Instant visibleAt;

    @TableField("created_at")
    private Instant createdAt;

    public String getProviderScope() { return providerScope; }
    public void setProviderScope(String providerScope) { this.providerScope = providerScope; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getProviderRefundId() { return providerRefundId; }
    public void setProviderRefundId(String providerRefundId) { this.providerRefundId = providerRefundId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }
    public String getOperationId() { return operationId; }
    public void setOperationId(String operationId) { this.operationId = operationId; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getVisibleAt() { return visibleAt; }
    public void setVisibleAt(Instant visibleAt) { this.visibleAt = visibleAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
