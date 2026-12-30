package com.hiera.api.web;

import com.hiera.aftersales.AfterSalesService;
import com.hiera.data.entity.Order;
import com.hiera.data.entity.OrderItem;
import com.hiera.fulfillment.FulfillmentService;
import com.hiera.order.OrderService;
import com.hiera.payment.PaymentService;
import com.hiera.platform.api.UserContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1")
public class OrderController {

    private final OrderService orders;
    private final PaymentService payments;
    private final FulfillmentService fulfillment;
    private final AfterSalesService afterSales;
    private final com.hiera.promotion.PromotionService promotions;

    public OrderController(OrderService orders, PaymentService payments,
                           FulfillmentService fulfillment, AfterSalesService afterSales,
                           com.hiera.promotion.PromotionService promotions) {
        this.orders = orders;
        this.payments = payments;
        this.fulfillment = fulfillment;
        this.afterSales = afterSales;
        this.promotions = promotions;
    }

    public record PlaceOrderRequest(String idempotencyKey, String addressJson, String memberLevel) {
    }

    public record CreatePaymentRequest(String idempotencyKey) {
    }

    public record RefundRequest(String idempotencyKey, BigDecimal amount, String reason, Long visibilityDelaySeconds) {
    }

    public record ShipRequest(String carrier, String trackingNo) {
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public Order place(@RequestBody PlaceOrderRequest body) {
        String id = orders.place(UserContext.userId(), body.idempotencyKey(), body.addressJson(), body.memberLevel());
        return orders.require(id);
    }

    @GetMapping("/orders")
    public List<Order> list() {
        return orders.listByUser(UserContext.userId());
    }

    @GetMapping("/orders/{id}")
    public Order get(@PathVariable String id) {
        Order order = orders.require(id);
        if (!UserContext.userId().equals(order.getUserId())) {
            throw new com.hiera.common.error.HieraException(com.hiera.common.error.ErrorCode.FORBIDDEN, "Not your order");
        }
        return order;
    }

    @GetMapping("/orders/{id}/items")
    public List<OrderItem> items(@PathVariable String id) {
        return orders.items(id);
    }

    @PostMapping("/orders/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public com.hiera.data.entity.Payment createPayment(@PathVariable String id, @RequestBody CreatePaymentRequest body) {
        return payments.createPayment(id, body.idempotencyKey());
    }

    @PostMapping("/payments/{id}/confirm")
    public com.hiera.data.entity.Payment confirmPayment(@PathVariable String id) {
        return payments.confirmSandboxPayment(id);
    }

    @PostMapping("/orders/{id}/ship")
    public Map<String, Object> ship(@PathVariable String id, @RequestBody ShipRequest body) {
        return Map.of("shipmentId", fulfillment.ship(id, body.carrier(), body.trackingNo()));
    }

    @PostMapping("/orders/{id}/receive")
    public Order receive(@PathVariable String id) {
        fulfillment.receive(id);
        return orders.require(id);
    }

    @PostMapping("/orders/{id}/complete")
    public Order complete(@PathVariable String id) {
        fulfillment.complete(id);
        return orders.require(id);
    }

    @PostMapping("/orders/{id}/refund")
    public Map<String, Object> refund(@PathVariable String id, @RequestBody RefundRequest body) {
        Duration delay = body.visibilityDelaySeconds() == null ? null : Duration.ofSeconds(body.visibilityDelaySeconds());
        var afterSale = afterSales.refund(id, body.idempotencyKey(), body.amount(), body.reason(), delay);
        boolean confirmed = "SUCCEEDED".equals(afterSale.getStatus())
                && payments.completionEvidence(afterSale.getId()) != null;
        return Map.of("afterSaleId", afterSale.getId(), "status", afterSale.getStatus(),
                "confirmed", confirmed,
                "providerRefundId", afterSale.getProviderRefundId() == null ? "" : afterSale.getProviderRefundId());
    }

    @GetMapping("/after-sales/{id}")
    public com.hiera.data.entity.AfterSale afterSale(@PathVariable String id) {
        return afterSales.get(id);
    }

    @GetMapping("/refunds")
    public List<com.hiera.data.entity.Refund> refunds() {
        return payments.listRefunds();
    }

    @PostMapping("/after-sales/reconcile")
    public Map<String, Object> reconcileAfterSales() {
        payments.reconcileRefunds();
        return Map.of("resolved", afterSales.reconcilePending());
    }


    @PostMapping("/coupons")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createCoupon(@RequestBody CreateCouponRequest body) {
        return Map.of("id", promotions.createCoupon(body.code(), body.discountAmount(), body.minSpend(), body.quantity()));
    }

    public record CreateCouponRequest(String code, BigDecimal discountAmount, BigDecimal minSpend, int quantity) {
    }
}
