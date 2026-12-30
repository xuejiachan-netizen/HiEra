package com.hiera.aftersales;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.id.SnowflakeId;
import com.hiera.data.entity.AfterSale;
import com.hiera.data.entity.Order;
import com.hiera.data.entity.Refund;
import com.hiera.data.mapper.AfterSaleMapper;
import com.hiera.order.OrderService;
import com.hiera.payment.PaymentService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;

/**
 * After-sales owns refund requests. The Agent handoff follows Q01:
 * write intent first (own transaction), call provider outside the transaction,
 * query-first reconciliation, and only claim completion with matched evidence.
 */
@Service
public class AfterSalesService {

    private static final Set<String> REFUNDABLE = Set.of("PAID", "SHIPPED", "RECEIVED", "COMPLETED");

    private final AfterSaleMapper afterSales;
    private final OrderService orders;
    private final PaymentService payments;
    private final SnowflakeId ids;
    private final long visibilityDelaySeconds;

    public AfterSalesService(AfterSaleMapper afterSales, OrderService orders,
                             PaymentService payments, SnowflakeId ids,
                             @Value("${hiera.refund.visibility-delay-seconds:0}") long visibilityDelaySeconds) {
        this.afterSales = afterSales;
        this.orders = orders;
        this.payments = payments;
        this.ids = ids;
        this.visibilityDelaySeconds = visibilityDelaySeconds;
    }

    /** Creates the after-sale intent first, then submits with the derived stable provider key (outside tx). */
    public AfterSale refund(String orderId, String idempotencyKey, BigDecimal amount, String reason) {
        return refund(orderId, idempotencyKey, amount, reason, null);
    }

    public AfterSale refund(String orderId, String idempotencyKey, BigDecimal amount, String reason,
                            Duration visibilityDelay) {
        AfterSale existing = afterSales.selectOne(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getIdempotencyKey, idempotencyKey)
                .last("LIMIT 1"));
        if (existing != null) {
            if (existing.getAmount().compareTo(amount) != 0) {
                throw new HieraException(ErrorCode.DUPLICATE_REQUEST, "Idempotency key reused with different amount");
            }
            // Resume existing intent with the same provider key; never create a new operation.
            Refund intent = payments.findRefundByAfterSale(existing.getId());
            if (intent != null && !"SUCCEEDED".equals(intent.getStatus())) {
                payments.submitRefund(intent.getId(), null);
            }
            syncFromPayment(existing);
            return existing;
        }
        Order order = orders.require(orderId);
        if (!REFUNDABLE.contains(order.getStatus())) {
            throw new HieraException(ErrorCode.INVALID_STATE, "Order not refundable: " + order.getStatus());
        }
        var payment = payments.findSucceededPaymentForOrder(orderId);
        if (payment == null) {
            throw new HieraException(ErrorCode.NOT_FOUND, "No succeeded payment for " + orderId);
        }
        Instant now = Instant.now();
        String id = ids.nextString();
        String providerKey = "refund:" + id;
        AfterSale row = new AfterSale();
        row.setId(id);
        row.setOrderId(orderId);
        row.setUserId(order.getUserId());
        row.setType("REFUND");
        row.setReason(reason);
        row.setAmount(amount);
        row.setCurrency(order.getCurrency());
        row.setStatus("CREATED");
        row.setIdempotencyKey(idempotencyKey);
        row.setProviderScope(PaymentService.PROVIDER_SCOPE);
        row.setAccountScope(PaymentService.PROVIDER_SCOPE);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        // Transaction 1: commit the intent before any provider call.
        afterSales.insert(row);
        Refund intent = payments.createRefundIntent(payment.getId(), amount, id, providerKey,
                PaymentService.PROVIDER_SCOPE, visibilityDelay);

        // Transaction 2: call provider outside the business transaction; timeout -> UNKNOWN.
        Duration delay = visibilityDelay != null ? visibilityDelay : Duration.ofSeconds(visibilityDelaySeconds);
        payments.submitRefund(intent.getId(), delay.isZero() ? null : delay);
        syncFromPayment(row);
        return row;
    }

    public AfterSale get(String id) {
        return afterSales.selectById(id);
    }

    public java.util.List<AfterSale> listByOrder(String orderId) {
        return afterSales.selectList(new LambdaQueryWrapper<AfterSale>()
                .eq(AfterSale::getOrderId, orderId)
                .orderByDesc(AfterSale::getCreatedAt));
    }

    /** Query-first reconciliation; late receipts are re-associated to the original operation. */
    public int reconcilePending() {
        var pending = afterSales.selectList(new LambdaQueryWrapper<AfterSale>()
                .in(AfterSale::getStatus, java.util.List.of("CREATED", "PROCESSING", "UNKNOWN")));
        int resolved = 0;
        for (AfterSale row : pending) {
            Refund refund = payments.findRefundByAfterSale(row.getId());
            if (refund == null) continue;
            // Only use authoritative matched receipt; never order-level success.
            Refund evidence = payments.completionEvidence(row.getId());
            if (evidence != null) {
                afterSales.update(null, new LambdaUpdateWrapper<AfterSale>()
                        .set(AfterSale::getStatus, "SUCCEEDED")
                        .set(AfterSale::getProviderRefundId, evidence.getExternalRef())
                        .set(AfterSale::getEvidenceRef, "provider:" + evidence.getExternalRef())
                        .set(AfterSale::getUpdatedAt, Instant.now())
                        .eq(AfterSale::getId, row.getId()));
                orders.transition(row.getOrderId(), "REFUNDING", "refund reconciled");
                orders.transition(row.getOrderId(), "REFUNDED", "refund completed");
                resolved++;
            } else if ("HANDOFF".equals(refund.getStatus())) {
                afterSales.update(null, new LambdaUpdateWrapper<AfterSale>()
                        .set(AfterSale::getStatus, "HANDOFF")
                        .set(AfterSale::getHandoffReason, refund.getLastError())
                        .set(AfterSale::getUpdatedAt, Instant.now())
                        .eq(AfterSale::getId, row.getId()));
                resolved++;
            }
        }
        return resolved;
    }

    private void syncFromPayment(AfterSale row) {
        Refund refund = payments.findRefundByAfterSale(row.getId());
        if (refund == null) return;
        String status = switch (refund.getStatus()) {
            case "SUCCEEDED" -> "SUCCEEDED";
            case "HANDOFF" -> "HANDOFF";
            case "FAILED" -> "FAILED";
            default -> "PROCESSING";
        };
        afterSales.update(null, new LambdaUpdateWrapper<AfterSale>()
                .set(AfterSale::getStatus, status)
                .set(AfterSale::getProviderRefundId, refund.getExternalRef())
                .set(AfterSale::getUpdatedAt, Instant.now())
                .eq(AfterSale::getId, row.getId()));
        row.setStatus(status);
        row.setProviderRefundId(refund.getExternalRef());
        if ("SUCCEEDED".equals(status)) {
            String orderStatus = orders.require(row.getOrderId()).getStatus();
            if (!"REFUNDED".equals(orderStatus)) {
                if (!"REFUNDING".equals(orderStatus)) {
                    orders.transition(row.getOrderId(), "REFUNDING", "refund " + row.getAmount().toPlainString());
                }
                orders.transition(row.getOrderId(), "REFUNDED", "refund completed");
            }
        } else if ("HANDOFF".equals(status)) {
            String orderStatus = orders.require(row.getOrderId()).getStatus();
            if (!"REFUNDING".equals(orderStatus) && !"REFUNDED".equals(orderStatus)) {
                orders.transition(row.getOrderId(), "REFUNDING", "refund handoff: " + refund.getLastError());
            }
        }
    }
}
