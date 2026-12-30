package com.hiera.catalog;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.Category;
import com.hiera.data.entity.Sku;
import com.hiera.data.entity.Spu;
import com.hiera.data.mapper.CatalogJoinMapper;
import com.hiera.data.mapper.CategoryMapper;
import com.hiera.data.mapper.SkuMapper;
import com.hiera.data.mapper.SpuMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Catalog owns categories, brands, SPUs and SKUs. Prices live in Pricing, never here. */
@Service
public class CatalogService {

    private final CategoryMapper categories;
    private final SpuMapper spus;
    private final SkuMapper skus;
    private final CatalogJoinMapper joins;

    public CatalogService(CategoryMapper categories, SpuMapper spus, SkuMapper skus,
                          CatalogJoinMapper joins) {
        this.categories = categories;
        this.spus = spus;
        this.skus = skus;
        this.joins = joins;
    }

    public String createCategory(String parentId, String name) {
        String id = UUID.randomUUID().toString();
        Category row = new Category();
        row.setId(id);
        row.setParentId(parentId);
        row.setName(name);
        row.setStatus("ACTIVE");
        categories.insert(row);
        return id;
    }

    public String createSpu(String categoryId, String brandId, String title, String description) {
        String id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Spu row = new Spu();
        row.setId(id);
        row.setCategoryId(categoryId);
        row.setBrandId(brandId);
        row.setTitle(title);
        row.setDescription(description);
        row.setStatus("ACTIVE");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        spus.insert(row);
        return id;
    }

    public String createSku(String spuId, String skuCode, String attributes) {
        String id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Sku row = new Sku();
        row.setId(id);
        row.setSpuId(spuId);
        row.setSkuCode(skuCode);
        row.setAttributes(attributes == null ? "{}" : attributes);
        row.setStatus("DRAFT");
        row.setVersion(1L);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        if (skus.insert(row) != 1) throw new HieraException(ErrorCode.INVALID_REQUEST, "Cannot create SKU");
        return id;
    }

    @Transactional
    public void setSkuStatus(String skuId, String status) {
        if (!List.of("ACTIVE", "DRAFT", "OFF_SHELF").contains(status)) {
            throw new HieraException(ErrorCode.INVALID_REQUEST, "Bad status: " + status);
        }
        int updated = skus.update(null, new LambdaUpdateWrapper<Sku>()
                .set(Sku::getStatus, status)
                .setSql("version = version + 1")
                .set(Sku::getUpdatedAt, Instant.now())
                .eq(Sku::getId, skuId));
        if (updated == 0) throw new HieraException(ErrorCode.NOT_FOUND, "SKU not found: " + skuId);
    }

    public List<Map<String, Object>> listActiveSkus() {
        return joins.listActiveSkus();
    }

    public Map<String, Object> requireActiveSku(String skuId) {
        Map<String, Object> row = joins.findActiveSku(skuId);
        if (row == null) throw new HieraException(ErrorCode.NOT_FOUND, "Active SKU not found: " + skuId);
        return row;
    }
}
