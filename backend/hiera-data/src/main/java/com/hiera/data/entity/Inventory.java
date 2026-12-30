package com.hiera.data.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

/** MyBatis-Plus entity mapped to {@code inventory}. */
@TableName("inventory")
public class Inventory {

    @TableId("sku_id")
    private String skuId;

    @TableField("sale_limit")
    private Long saleLimit;

    @TableField
    private Long available;

    @TableField
    private Long reserved;

    @TableField
    private Long confirmed;

    @TableField
    private Long version;

    @TableField("updated_at")
    private Instant updatedAt;

    public String getSkuId() { return skuId; }
    public void setSkuId(String skuId) { this.skuId = skuId; }
    public Long getSaleLimit() { return saleLimit; }
    public void setSaleLimit(Long saleLimit) { this.saleLimit = saleLimit; }
    public Long getAvailable() { return available; }
    public void setAvailable(Long available) { this.available = available; }
    public Long getReserved() { return reserved; }
    public void setReserved(Long reserved) { this.reserved = reserved; }
    public Long getConfirmed() { return confirmed; }
    public void setConfirmed(Long confirmed) { this.confirmed = confirmed; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
