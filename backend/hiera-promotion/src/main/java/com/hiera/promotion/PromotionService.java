package com.hiera.promotion;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.Coupon;
import com.hiera.data.entity.UserCoupon;
import com.hiera.data.mapper.CouponMapper;
import com.hiera.data.mapper.PromotionJoinMapper;
import com.hiera.data.mapper.UserCouponMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Promotion owns coupons and simple full-reduction rules. Discount never exceeds payable subtotal. */
@Service
public class PromotionService {

    private final CouponMapper coupons;
    private final UserCouponMapper userCoupons;
    private final PromotionJoinMapper joins;

    public PromotionService(CouponMapper coupons, UserCouponMapper userCoupons, PromotionJoinMapper joins) {
        this.coupons = coupons;
        this.userCoupons = userCoupons;
        this.joins = joins;
    }

    public String createCoupon(String code, BigDecimal discountAmount, BigDecimal minSpend, int quantity) {
        String id = UUID.randomUUID().toString();
        Instant now = Instant.now();
        Coupon row = new Coupon();
        row.setId(id);
        row.setCode(code);
        row.setDiscountAmount(discountAmount);
        row.setMinSpend(minSpend == null ? BigDecimal.ZERO : minSpend);
        row.setCurrency("CNY");
        row.setTotalQuantity(quantity);
        row.setIssuedQuantity(0);
        row.setValidFrom(now.minusSeconds(60));
        row.setValidTo(now.plusSeconds(86400L * 365));
        coupons.insert(row);
        return id;
    }

    @Transactional
    public String acquireCoupon(String couponId, String userId) {
        Instant now = Instant.now();
        coupons.update(null, new LambdaUpdateWrapper<Coupon>()
                .setSql("issued_quantity = issued_quantity + 1")
                .eq(Coupon::getId, couponId)
                .gt(Coupon::getValidTo, now)
                .last("AND issued_quantity < total_quantity"));
        String id = UUID.randomUUID().toString();
        UserCoupon row = new UserCoupon();
        row.setId(id);
        row.setCouponId(couponId);
        row.setUserId(userId);
        row.setStatus("AVAILABLE");
        row.setAcquiredAt(now);
        try {
            userCoupons.insert(row);
        } catch (DuplicateKeyException e) {
            throw new HieraException(ErrorCode.DUPLICATE_REQUEST, "Coupon already acquired");
        }
        return id;
    }

    public BigDecimal bestDiscount(String userId, BigDecimal subtotal, Instant at) {
        BigDecimal best = BigDecimal.ZERO;
        for (Map<String, Object> row : joins.eligibleCoupons(userId, at, subtotal)) {
            BigDecimal d = (BigDecimal) row.get("discount_amount");
            if (d != null && d.compareTo(best) > 0) best = d;
        }
        return best.min(subtotal);
    }

    @Transactional
    public String consumeBestCoupon(String userId, BigDecimal subtotal, String orderId, Instant at) {
        List<Map<String, Object>> rows = joins.eligibleCoupons(userId, at, subtotal);
        if (rows.isEmpty()) return null;
        String userCouponId = (String) rows.getFirst().get("id");
        int updated = userCoupons.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .set(UserCoupon::getStatus, "USED")
                .set(UserCoupon::getOrderId, orderId)
                .set(UserCoupon::getUsedAt, at)
                .eq(UserCoupon::getId, userCouponId)
                .eq(UserCoupon::getStatus, "AVAILABLE"));
        if (updated != 1) throw new HieraException(ErrorCode.DUPLICATE_REQUEST, "Coupon already consumed");
        return userCouponId;
    }

    @Transactional
    public void releaseCoupon(String orderId) {
        userCoupons.update(null, new LambdaUpdateWrapper<UserCoupon>()
                .set(UserCoupon::getStatus, "AVAILABLE")
                .set(UserCoupon::getOrderId, null)
                .set(UserCoupon::getUsedAt, null)
                .eq(UserCoupon::getOrderId, orderId)
                .eq(UserCoupon::getStatus, "USED"));
    }
}
