package com.hiera.data.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Read-only join queries for coupon eligibility. */
@Mapper
public interface PromotionJoinMapper {

    @Select("""
            SELECT uc.id, c.discount_amount FROM user_coupons uc
            JOIN coupons c ON c.id = uc.coupon_id
            WHERE uc.user_id = #{userId} AND uc.status = 'AVAILABLE'
              AND c.valid_from <= #{at} AND c.valid_to > #{at} AND c.min_spend <= #{subtotal}
            ORDER BY c.discount_amount DESC
            """)
    List<Map<String, Object>> eligibleCoupons(String userId, Instant at, java.math.BigDecimal subtotal);
}
