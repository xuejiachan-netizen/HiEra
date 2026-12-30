package com.hiera.data.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.Instant;

/** MyBatis-Plus entity mapped to {@code inventory_ledger}. */
@TableName("inventory_ledger")
public class InventoryLedger {

    @TableId("id")
    private String id;

    @TableField("sku_id")
    private String skuId;

    @TableField("delta_available")
    private Long deltaAvailable;

    @TableField("delta_reserved")
    private Long deltaReserved;

    @TableField("delta_confirmed")
    private Long deltaConfirmed;

    @TableField
    private String reason;

    @TableField("ref_id")
    private String refId;

    @TableField("created_at")
    private Instant createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSkuId() { return skuId; }
    public void setSkuId(String skuId) { this.skuId = skuId; }
    public Long getDeltaAvailable() { return deltaAvailable; }
    public void setDeltaAvailable(Long deltaAvailable) { this.deltaAvailable = deltaAvailable; }
    public Long getDeltaReserved() { return deltaReserved; }
    public void setDeltaReserved(Long deltaReserved) { this.deltaReserved = deltaReserved; }
    public Long getDeltaConfirmed() { return deltaConfirmed; }
    public void setDeltaConfirmed(Long deltaConfirmed) { this.deltaConfirmed = deltaConfirmed; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getRefId() { return refId; }
    public void setRefId(String refId) { this.refId = refId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
