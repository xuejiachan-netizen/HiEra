package com.hiera.fulfillment;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.data.entity.Shipment;
import com.hiera.data.mapper.ShipmentMapper;
import com.hiera.order.OrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Fulfillment owns shipments and logistics traces; only PAID orders can ship. */
@Service
public class FulfillmentService {

    private final ShipmentMapper shipments;
    private final OrderService orders;

    public FulfillmentService(ShipmentMapper shipments, OrderService orders) {
        this.shipments = shipments;
        this.orders = orders;
    }

    @Transactional
    public String ship(String orderId, String carrier, String trackingNo) {
        orders.transition(orderId, "SHIPPED", "shipped via " + carrier);
        Instant now = Instant.now();
        String id = UUID.randomUUID().toString();
        Shipment row = new Shipment();
        row.setId(id);
        row.setOrderId(orderId);
        row.setCarrier(carrier);
        row.setTrackingNo(trackingNo);
        row.setStatus("SHIPPED");
        row.setShippedAt(now);
        row.setCreatedAt(now);
        shipments.insert(row);
        return id;
    }

    @Transactional
    public void receive(String orderId) {
        orders.transition(orderId, "RECEIVED", "delivered");
        shipments.update(null, new LambdaUpdateWrapper<Shipment>()
                .set(Shipment::getStatus, "RECEIVED")
                .set(Shipment::getReceivedAt, Instant.now())
                .eq(Shipment::getOrderId, orderId));
    }

    @Transactional
    public void complete(String orderId) {
        orders.transition(orderId, "COMPLETED", "buyer confirmed");
    }

    public List<Shipment> byOrder(String orderId) {
        return shipments.selectList(new LambdaQueryWrapper<Shipment>().eq(Shipment::getOrderId, orderId));
    }
}
