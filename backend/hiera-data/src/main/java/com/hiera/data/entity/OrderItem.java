package com.hiera.data.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;

/** MyBatis-Plus entity mapped to {@code order_items}. */
@TableName("order_items")
public class OrderItem {

    @TableId("id")
    private String id;

    @TableField("order_id")
    private String orderId;

    @TableField("sku_id")
    private String skuId;

    @TableField("sku_title")
    private String skuTitle;

    @TableField
    private Integer quantity;

    @TableField("unit_price")
    private BigDecimal unitPrice;

    @TableField("price_snapshot_id")
    private String priceSnapshotId;

    @TableField
    private BigDecimal subtotal;

    @TableField
    private String currency;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getSkuId() { return skuId; }
    public void setSkuId(String skuId) { this.skuId = skuId; }
    public String getSkuTitle() { return skuTitle; }
    public void setSkuTitle(String skuTitle) { this.skuTitle = skuTitle; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public String getPriceSnapshotId() { return priceSnapshotId; }
    public void setPriceSnapshotId(String priceSnapshotId) { this.priceSnapshotId = priceSnapshotId; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
