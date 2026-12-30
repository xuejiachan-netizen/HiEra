package com.hiera.inventory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.Inventory;
import com.hiera.data.entity.InventoryLedger;
import com.hiera.data.entity.InventoryReservation;
import com.hiera.data.mapper.InventoryLedgerMapper;
import com.hiera.data.mapper.InventoryMapper;
import com.hiera.data.mapper.InventoryReservationMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Inventory owns stock conservation: sale_limit = available + reserved + confirmed.
 * Reservation always uses a conditional UPDATE so concurrent requests can never oversell.
 */
@Service
public class InventoryService {

    private final InventoryMapper inventory;
    private final InventoryReservationMapper reservations;
    private final InventoryLedgerMapper ledger;

    public InventoryService(InventoryMapper inventory, InventoryReservationMapper reservations,
                            InventoryLedgerMapper ledger) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.ledger = ledger;
    }

    public void setStock(String skuId, long saleLimit, long available) {
        if (available < 0 || available > saleLimit) {
            throw new HieraException(ErrorCode.INVALID_REQUEST, "Invalid stock values");
        }
        Inventory row = new Inventory();
        row.setSkuId(skuId);
        row.setSaleLimit(saleLimit);
        row.setAvailable(available);
        row.setReserved(0L);
        row.setConfirmed(0L);
        row.setUpdatedAt(Instant.now());
        // Upsert is expressed once as a mapper annotation; all other SQL stays in wrappers.
        inventory.upsert(row);
    }

    @Transactional
    public String reserve(String skuId, int quantity, String orderId, Instant expiresAt) {
        if (quantity <= 0) throw new HieraException(ErrorCode.INVALID_REQUEST, "quantity must be > 0");
        Instant now = Instant.now();
        int updated = inventory.update(null, new LambdaUpdateWrapper<Inventory>()
                .setSql("available = available - " + quantity)
                .setSql("reserved = reserved + " + quantity)
                .setSql("version = version + 1")
                .set(Inventory::getUpdatedAt, now)
                .eq(Inventory::getSkuId, skuId)
                .ge(Inventory::getAvailable, quantity));
        if (updated != 1) {
            throw new HieraException(ErrorCode.OUT_OF_STOCK, "Insufficient available stock for SKU " + skuId);
        }
        String reservationId = UUID.randomUUID().toString();
        InventoryReservation row = new InventoryReservation();
        row.setId(reservationId);
        row.setSkuId(skuId);
        row.setOrderId(orderId);
        row.setQuantity(quantity);
        row.setStatus("RESERVED");
        row.setCreatedAt(now);
        row.setExpiresAt(expiresAt);
        reservations.insert(row);
        appendLedger(skuId, -quantity, quantity, 0, "RESERVE", orderId);
        return reservationId;
    }

    @Transactional
    public void confirm(String skuId, int quantity, String orderId) {
        Instant now = Instant.now();
        int updated = inventory.update(null, new LambdaUpdateWrapper<Inventory>()
                .setSql("reserved = reserved - " + quantity)
                .setSql("confirmed = confirmed + " + quantity)
                .setSql("version = version + 1")
                .set(Inventory::getUpdatedAt, now)
                .eq(Inventory::getSkuId, skuId)
                .ge(Inventory::getReserved, quantity));
        if (updated != 1) {
            throw new HieraException(ErrorCode.INVALID_STATE, "Cannot confirm reservation for SKU " + skuId);
        }
        reservations.update(null, new LambdaUpdateWrapper<InventoryReservation>()
                .set(InventoryReservation::getStatus, "CONFIRMED")
                .set(InventoryReservation::getResolvedAt, now)
                .eq(InventoryReservation::getOrderId, orderId)
                .eq(InventoryReservation::getSkuId, skuId)
                .eq(InventoryReservation::getStatus, "RESERVED"));
        appendLedger(skuId, 0, -quantity, quantity, "CONFIRM", orderId);
    }

    @Transactional
    public void releaseByOrder(String orderId) {
        List<InventoryReservation> rows = reservations.selectList(new LambdaQueryWrapper<InventoryReservation>()
                .eq(InventoryReservation::getOrderId, orderId)
                .eq(InventoryReservation::getStatus, "RESERVED"));
        Instant now = Instant.now();
        for (InventoryReservation row : rows) {
            int qty = row.getQuantity();
            String skuId = row.getSkuId();
            inventory.update(null, new LambdaUpdateWrapper<Inventory>()
                    .setSql("available = available + " + qty)
                    .setSql("reserved = reserved - " + qty)
                    .setSql("version = version + 1")
                    .set(Inventory::getUpdatedAt, now)
                    .eq(Inventory::getSkuId, skuId)
                    .ge(Inventory::getReserved, qty));
            reservations.update(null, new LambdaUpdateWrapper<InventoryReservation>()
                    .set(InventoryReservation::getStatus, "RELEASED")
                    .set(InventoryReservation::getResolvedAt, now)
                    .eq(InventoryReservation::getId, row.getId()));
            appendLedger(skuId, qty, -qty, 0, "RELEASE", orderId);
        }
    }

    private void appendLedger(String skuId, long da, long dr, long dc, String reason, String refId) {
        InventoryLedger row = new InventoryLedger();
        row.setId(UUID.randomUUID().toString());
        row.setSkuId(skuId);
        row.setDeltaAvailable(da);
        row.setDeltaReserved(dr);
        row.setDeltaConfirmed(dc);
        row.setReason(reason);
        row.setRefId(refId);
        row.setCreatedAt(Instant.now());
        ledger.insert(row);
    }
}
