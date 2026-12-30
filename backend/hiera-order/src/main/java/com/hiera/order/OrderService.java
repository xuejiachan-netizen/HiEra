package com.hiera.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.cart.CartService;
import com.hiera.checkout.CheckoutService;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.common.id.SnowflakeId;
import com.hiera.data.entity.Order;
import com.hiera.data.entity.OrderItem;
import com.hiera.data.entity.OrderStateLog;
import com.hiera.data.mapper.OrderItemMapper;
import com.hiera.data.mapper.OrderMapper;
import com.hiera.data.mapper.OrderStateLogMapper;
import com.hiera.inventory.InventoryService;
import com.hiera.platform.outbox.OutboxWriter;
import com.hiera.promotion.PromotionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Order owns the state machine and price snapshots.
 * Order + reservation + coupon consumption + outbox event commit in one local PG transaction.
 */
@Service
public class OrderService {

    private final OrderMapper orders;
    private final OrderItemMapper orderItems;
    private final OrderStateLogMapper stateLogs;
    private final CheckoutService checkout;
    private final InventoryService inventory;
    private final PromotionService promotions;
    private final CartService cart;
    private final OutboxWriter outbox;
    private final SnowflakeId ids;

    public OrderService(OrderMapper orders, OrderItemMapper orderItems, OrderStateLogMapper stateLogs,
                        CheckoutService checkout, InventoryService inventory, PromotionService promotions,
                        CartService cart, OutboxWriter outbox, SnowflakeId ids) {
        this.orders = orders;
        this.orderItems = orderItems;
        this.stateLogs = stateLogs;
        this.checkout = checkout;
        this.inventory = inventory;
        this.promotions = promotions;
        this.cart = cart;
        this.outbox = outbox;
        this.ids = ids;
    }

    @Transactional
    public String place(String userId, String idempotencyKey, String addressJson, String memberLevel) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new HieraException(ErrorCode.INVALID_REQUEST, "idempotencyKey required");
        }
        Order existing = orders.selectOne(new LambdaQueryWrapper<Order>()
                .select(Order::getId)
                .eq(Order::getIdempotencyKey, idempotencyKey)
                .last("LIMIT 1"));
        if (existing != null) return existing.getId();

        CheckoutService.Quote quote = checkout.quote(userId, memberLevel);
        Instant now = Instant.now();
        String orderId = ids.nextString();
        String orderNo = "EC" + orderId;
        Instant expiresAt = now.plusSeconds(30 * 60);

        Order order = new Order();
        order.setId(orderId);
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setAddressSnapshot(addressJson == null ? "{}" : addressJson);
        order.setSubtotal(quote.subtotal());
        order.setDiscount(quote.discount());
        order.setFreight(quote.freight());
        order.setPayable(quote.payable());
        order.setCurrency(quote.currency());
        order.setStatus("PENDING_PAY");
        order.setIdempotencyKey(idempotencyKey);
        order.setExpiresAt(expiresAt);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orders.insert(order);

        for (CheckoutService.Line line : quote.lines()) {
            OrderItem item = new OrderItem();
            item.setId(UUID.randomUUID().toString());
            item.setOrderId(orderId);
            item.setSkuId(line.skuId());
            item.setSkuTitle("SKU " + line.skuId());
            item.setQuantity(line.quantity());
            item.setUnitPrice(line.unitPrice());
            item.setPriceSnapshotId(line.priceId());
            item.setSubtotal(line.subtotal());
            item.setCurrency(line.currency());
            orderItems.insert(item);
            inventory.reserve(line.skuId(), line.quantity(), orderId, expiresAt);
            cart.updateQuantity(userId, line.skuId(), 0);
        }
        promotions.consumeBestCoupon(userId, quote.subtotal(), orderId, now);
        appendStateLog(orderId, null, "PENDING_PAY", "created");
        outbox.append(com.hiera.common.event.DomainEvent.of(
                ids.nextString(), "order", orderId, "ORDER_CREATED", "order.events",
                Map.of("userId", userId, "payable", quote.payable().toPlainString(), "currency", quote.currency()), now));
        return orderId;
    }

    @Transactional
    public void transition(String orderId, String toStatus, String reason) {
        Order order = require(orderId);
        String from = order.getStatus();
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(toStatus)) {
            throw new HieraException(ErrorCode.INVALID_STATE, from + " -> " + toStatus);
        }
        orders.update(null, new LambdaUpdateWrapper<Order>()
                .set(Order::getStatus, toStatus)
                .set(Order::getUpdatedAt, Instant.now())
                .eq(Order::getId, orderId));
        appendStateLog(orderId, from, toStatus, reason);
        outbox.append(com.hiera.common.event.DomainEvent.of(
                ids.nextString(), "order", orderId, "ORDER_" + toStatus, "order.events",
                Map.of("from", from, "to", toStatus), Instant.now()));
    }

    @Transactional
    public void cancelExpired(String orderId) {
        Order order = require(orderId);
        if (!"PENDING_PAY".equals(order.getStatus())) return;
        inventory.releaseByOrder(orderId);
        promotions.releaseCoupon(orderId);
        transition(orderId, "CANCELLED", "payment timeout");
    }

    public Order require(String orderId) {
        Order order = orders.selectById(orderId);
        if (order == null) throw new HieraException(ErrorCode.NOT_FOUND, "Order not found: " + orderId);
        return order;
    }

    public List<Order> listByUser(String userId) {
        return orders.selectList(new LambdaQueryWrapper<Order>()
                .eq(Order::getUserId, userId)
                .orderByDesc(Order::getCreatedAt)
                .last("LIMIT 50"));
    }

    public List<OrderItem> items(String orderId) {
        return orderItems.selectList(new LambdaQueryWrapper<OrderItem>().eq(OrderItem::getOrderId, orderId));
    }

    private void appendStateLog(String orderId, String from, String to, String reason) {
        OrderStateLog row = new OrderStateLog();
        row.setId(UUID.randomUUID().toString());
        row.setOrderId(orderId);
        row.setFromStatus(from);
        row.setToStatus(to);
        row.setReason(reason);
        row.setCreatedAt(Instant.now());
        stateLogs.insert(row);
    }

    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "PENDING_PAY", Set.of("PAID", "CANCELLED"),
            "PAID", Set.of("SHIPPED", "REFUNDING"),
            "SHIPPED", Set.of("RECEIVED"),
            "RECEIVED", Set.of("COMPLETED", "REFUNDING"),
            "COMPLETED", Set.of("REFUNDING"),
            "REFUNDING", Set.of("REFUNDED", "PAID"));
}
