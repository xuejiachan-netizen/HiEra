package com.hiera.payment;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.id.SnowflakeId;
import com.hiera.data.entity.Payment;
import com.hiera.data.entity.PaymentAttempt;
import com.hiera.data.entity.ProviderRefundRecord;
import com.hiera.data.entity.Refund;
import com.hiera.data.mapper.PaymentAttemptMapper;
import com.hiera.data.mapper.PaymentMapper;
import com.hiera.data.mapper.RefundMapper;
import com.hiera.inventory.InventoryService;
import com.hiera.ledger.Ledger;
import com.hiera.ledger.LedgerEventType;
import com.hiera.data.entity.Order;
import com.hiera.order.OrderService;
import com.hiera.platform.outbox.OutboxWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Order-driven payment with idempotency and hash-chained ledger (retained HiEra core).
 *
 * TODO(退款手写): 下面退款相关方法体已清空，请按 Q01 思路手写：
 * 1. 先写退款意图（幂等键 + scope + 参数），再调渠道；
 * 2. 超时/不确定 = UNKNOWN，绝不换新幂等键、绝不直接判 FAILED；
 * 3. 恢复先按原操作查单，查不到且窗口过了才同键重试；
 * 4. 只有回执字段全部匹配（operationId/orderId/amount/currency/accountId/providerRefundId）
 *    才算 SUCCEEDED，否则 HANDOFF。
 */
@Service
public class PaymentService {

    public static final String PROVIDER_SCOPE = "ecommerce-sandbox";
    public static final Duration REFUND_POLL_INTERVAL = Duration.ofSeconds(5);
    public static final Duration REFUND_QUERY_WINDOW = Duration.ofSeconds(10);
    public static final Duration REFUND_HANDOFF_DEADLINE = Duration.ofMinutes(5);
    public static final int REFUND_MAX_ATTEMPTS = 3;

    private final PaymentMapper payments;
    private final PaymentAttemptMapper attempts;
    private final RefundMapper refunds;
    private final OrderService orders;
    private final InventoryService inventoryBridge;
    private final Ledger ledger;
    private final OutboxWriter outbox;
    private final SnowflakeId ids;
    private final Clock clock;

    public PaymentService(PaymentMapper payments, PaymentAttemptMapper attempts, RefundMapper refunds,
                          OrderService orders, InventoryService inventoryBridge, Ledger ledger,
                          OutboxWriter outbox, SnowflakeId ids, Clock clock) {
        this.payments = payments;
        this.attempts = attempts;
        this.refunds = refunds;
        this.orders = orders;
        this.inventoryBridge = inventoryBridge;
        this.ledger = ledger;
        this.outbox = outbox;
        this.ids = ids;
        this.clock = clock;
    }

    @Transactional
    public Payment createPayment(String orderId, String idempotencyKey) {
        Order order = orders.require(orderId);
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new HieraException(ErrorCode.INVALID_STATE, "Order not payable: " + order.getStatus());
        }
        Payment existing = payments.selectOne(new LambdaQueryWrapper<Payment>()
                .eq(Payment::getIdempotencyKey, idempotencyKey)
                .last("LIMIT 1"));
        if (existing != null) return existing;

        Instant now = clock.instant();
        Payment row = new Payment();
        String id = ids.nextString();
        row.setId(id);
        row.setOrderId(orderId);
        row.setTenantId("ecommerce");
        row.setMerchant(PROVIDER_SCOPE);
        row.setAmount(order.getPayable());
        row.setCurrency(order.getCurrency());
        row.setPurpose("order " + orderId);
        row.setIdempotencyKey(idempotencyKey);
        row.setStatus("PROCESSING");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        payments.insert(row);

        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setId(ids.nextString());
        attempt.setPaymentId(id);
        attempt.setChannel("sandbox");
        attempt.setStatus("PROCESSING");
        attempt.setCreatedAt(now);
        attempts.insert(attempt);

        ledger.append(id, "ecommerce", LedgerEventType.PAYMENT_SUBMITTED,
                Map.of("orderId", orderId, "amount", order.getPayable().toPlainString(),
                        "currency", String.valueOf(order.getCurrency())));
        return row;
    }

    @Transactional
    public Payment confirmSandboxPayment(String paymentId) {
        Payment payment = payments.selectById(paymentId);
        if (payment == null) throw new HieraException(ErrorCode.NOT_FOUND, "Payment not found");
        if ("SUCCEEDED".equals(payment.getStatus())) return payment;
        if (!"PROCESSING".equals(payment.getStatus())) {
            throw new HieraException(ErrorCode.INVALID_STATE, "Payment cannot be settled: " + payment.getStatus());
        }
        String orderId = payment.getOrderId();
        Instant now = clock.instant();
        payments.update(null, new LambdaUpdateWrapper<Payment>()
                .set(Payment::getStatus, "SUCCEEDED")
                .set(Payment::getUpdatedAt, now)
                .eq(Payment::getId, paymentId));
        attempts.update(null, new LambdaUpdateWrapper<PaymentAttempt>()
                .set(PaymentAttempt::getStatus, "SUCCEEDED")
                .set(PaymentAttempt::getExternalRef, "sandbox-" + paymentId)
                .eq(PaymentAttempt::getPaymentId, paymentId));
        ledger.append(paymentId, "ecommerce", LedgerEventType.PAYMENT_SETTLED,
                Map.of("orderId", String.valueOf(orderId), "amount", payment.getAmount().toPlainString()));
        orders.transition(orderId, "PAID", "payment settled");
        for (var item : orders.items(orderId)) {
            inventoryBridge.confirm(item.getSkuId(), item.getQuantity(), orderId);
        }
        outbox.append(com.hiera.common.event.DomainEvent.of(
                ids.nextString(), "payment", paymentId, "PAYMENT_SUCCEEDED", "payment.events",
                Map.of("orderId", String.valueOf(orderId)), now));
        payment.setStatus("SUCCEEDED");
        payment.setUpdatedAt(now);
        return payment;
    }

    // ======================= 退款（手写区） =======================

    /** TODO(手写): 阶段1/事务1 — 写退款意图。校验已支付、窗口期、累计退款不超已付金额；同键同参返回已有行。 */
    @Transactional
    public Refund createRefundIntent(String paymentId, BigDecimal amount, String afterSaleId,
                                     String idempotencyKey, String accountScope, Duration visibilityDelay) {
        throw new UnsupportedOperationException("TODO: 手写退款意图写入");
    }

    /** TODO(手写): 阶段2/事务外 — 用原幂等键提交/重试；不确定记 UNKNOWN 并安排轮询，不要换键。 */
    public Refund submitRefund(String refundId, Duration visibilityDelay) {
        throw new UnsupportedOperationException("TODO: 手写退款提交");
    }

    /** TODO(手写): 便捷入口 = createRefundIntent + submitRefund。 */
    public Refund refund(String paymentId, BigDecimal amount, String afterSaleId, String idempotencyKey,
                         String accountScope, Duration visibilityDelay) {
        throw new UnsupportedOperationException("TODO: 手写退款便捷入口");
    }

    /** TODO(手写): 到期轮询对账 — 先按操作查渠道回执，匹配才结算；窗口内只查不写；超 deadline 转 HANDOFF。 */
    @Transactional
    public void reconcileRefunds() {
        // TODO: 手写对账轮询
    }

    /** TODO(手写): 立即对账单个退款（忽略轮询退避）。 */
    @Transactional
    public void reconcileNow(String refundId) {
        // TODO: 手写单笔立即对账
    }

    /** TODO(手写): 严格回执匹配 — 任一字段不一致都返回 false。 */
    public boolean matchesRefund(ProviderRefundRecord receipt, Refund operation) {
        return false;
    }

    /** TODO(手写): 只有状态 SUCCEEDED 且回执匹配过，才作为完成证据返回。 */
    public Refund completionEvidence(String afterSaleId) {
        return null;
    }

    // ======================= 查询辅助（原有，保留） =======================

    public Refund getRefund(String refundId) {
        return refunds.selectById(refundId);
    }

    public Refund findRefundByAfterSale(String afterSaleId) {
        return refunds.selectOne(new LambdaQueryWrapper<Refund>()
                .eq(Refund::getAfterSaleId, afterSaleId)
                .orderByDesc(Refund::getCreatedAt)
                .last("LIMIT 1"));
    }

    public List<Refund> listRefunds() {
        return refunds.selectList(new LambdaQueryWrapper<Refund>().orderByDesc(Refund::getCreatedAt).last("LIMIT 100"));
    }

    public Payment findSucceededPaymentForOrder(String orderId) {
        return payments.selectOne(new LambdaQueryWrapper<Payment>()
                .eq(Payment::getOrderId, orderId)
                .eq(Payment::getStatus, "SUCCEEDED")
                .orderByDesc(Payment::getCreatedAt)
                .last("LIMIT 1"));
    }
}
