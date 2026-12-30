package com.hiera.api.web;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.Inventory;
import com.hiera.data.entity.InventoryLedger;
import com.hiera.data.mapper.InventoryLedgerMapper;
import com.hiera.data.mapper.InventoryMapper;
import com.hiera.inventory.InventoryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/inventory")
public class InventoryController {

    private final InventoryService inventory;
    private final InventoryMapper stock;
    private final InventoryLedgerMapper ledger;

    public InventoryController(InventoryService inventory, InventoryMapper stock, InventoryLedgerMapper ledger) {
        this.inventory = inventory;
        this.stock = stock;
        this.ledger = ledger;
    }

    public record StockRequest(long saleLimit, long available) {
    }

    @GetMapping("/{skuId}")
    public Inventory get(@PathVariable String skuId) {
        Inventory row = stock.selectById(skuId);
        if (row == null) throw new HieraException(ErrorCode.NOT_FOUND, "Inventory not found: " + skuId);
        return row;
    }

    @GetMapping("/{skuId}/ledger")
    public List<InventoryLedger> ledger(@PathVariable String skuId) {
        return ledger.selectList(new LambdaQueryWrapper<InventoryLedger>()
                .eq(InventoryLedger::getSkuId, skuId)
                .orderByDesc(InventoryLedger::getCreatedAt)
                .last("LIMIT 100"));
    }
}
