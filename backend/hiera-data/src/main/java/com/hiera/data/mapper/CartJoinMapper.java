package com.hiera.data.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** Read-only join query for cart projections. */
@Mapper
public interface CartJoinMapper {

    @Select("""
            SELECT c.id, c.sku_id, c.quantity, c.selected, k.status AS sku_status, p.title
            FROM cart_items c
            LEFT JOIN skus k ON k.id = c.sku_id
            LEFT JOIN spus p ON p.id = k.spu_id
            WHERE c.user_id = #{userId} ORDER BY c.created_at
            """)
    List<Map<String, Object>> listByUser(String userId);
}
