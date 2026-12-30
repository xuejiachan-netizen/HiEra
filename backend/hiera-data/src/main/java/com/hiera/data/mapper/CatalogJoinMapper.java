package com.hiera.data.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** Read-only join queries for catalog projections. */
@Mapper
public interface CatalogJoinMapper {

    @Select("""
            SELECT k.id, k.spu_id, k.sku_code, k.attributes, s.title, s.category_id, s.brand_id
            FROM skus k JOIN spus s ON s.id = k.spu_id
            WHERE k.status = 'ACTIVE' AND s.status = 'ACTIVE'
            ORDER BY k.created_at DESC LIMIT 100
            """)
    List<Map<String, Object>> listActiveSkus();

    @Select("""
            SELECT k.id, k.spu_id, k.sku_code, s.title
            FROM skus k JOIN spus s ON s.id = k.spu_id
            WHERE k.id = #{skuId} AND k.status = 'ACTIVE' AND s.status = 'ACTIVE'
            """)
    Map<String, Object> findActiveSku(String skuId);
}
