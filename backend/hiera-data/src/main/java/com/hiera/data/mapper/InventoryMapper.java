package com.hiera.data.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hiera.data.entity.Inventory;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    @Insert("""
            INSERT INTO inventory (sku_id, sale_limit, available, reserved, confirmed, updated_at)
            VALUES (#{skuId}, #{saleLimit}, #{available}, 0, 0, #{updatedAt})
            ON CONFLICT (sku_id) DO UPDATE SET
                sale_limit = EXCLUDED.sale_limit,
                available = EXCLUDED.available,
                updated_at = EXCLUDED.updated_at
            """)
    int upsert(Inventory row);
}
