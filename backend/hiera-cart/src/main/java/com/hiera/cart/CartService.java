package com.hiera.cart;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.CartItem;
import com.hiera.data.mapper.CartItemMapper;
import com.hiera.data.mapper.CartJoinMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cart uses PostgreSQL as source of truth; Redis is an optional cache layer. */
@Service
public class CartService {

    private final CartItemMapper items;
    private final CartJoinMapper joins;

    public CartService(CartItemMapper items, CartJoinMapper joins) {
        this.items = items;
        this.joins = joins;
    }

    public void addItem(String userId, String skuId, int quantity) {
        if (quantity <= 0) throw new HieraException(ErrorCode.INVALID_REQUEST, "quantity must be > 0");
        Instant now = Instant.now();
        CartItem existing = items.selectOne(new LambdaQueryWrapper<CartItem>()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSkuId, skuId));
        if (existing == null) {
            CartItem row = new CartItem();
            row.setId(UUID.randomUUID().toString());
            row.setUserId(userId);
            row.setSkuId(skuId);
            row.setQuantity(quantity);
            row.setSelected(true);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            items.insert(row);
        } else {
            items.update(null, new LambdaUpdateWrapper<CartItem>()
                    .setSql("quantity = quantity + " + quantity)
                    .set(CartItem::getSelected, true)
                    .set(CartItem::getUpdatedAt, now)
                    .eq(CartItem::getId, existing.getId()));
        }
    }

    public void updateQuantity(String userId, String skuId, int quantity) {
        Instant now = Instant.now();
        if (quantity <= 0) {
            items.delete(new LambdaQueryWrapper<CartItem>()
                    .eq(CartItem::getUserId, userId)
                    .eq(CartItem::getSkuId, skuId));
            return;
        }
        items.update(null, new LambdaUpdateWrapper<CartItem>()
                .set(CartItem::getQuantity, quantity)
                .set(CartItem::getUpdatedAt, now)
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSkuId, skuId));
    }

    public void setSelected(String userId, String skuId, boolean selected) {
        items.update(null, new LambdaUpdateWrapper<CartItem>()
                .set(CartItem::getSelected, selected)
                .set(CartItem::getUpdatedAt, Instant.now())
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getSkuId, skuId));
    }

    public void clearForUser(String userId) {
        items.delete(new LambdaQueryWrapper<CartItem>().eq(CartItem::getUserId, userId));
    }

    public List<Map<String, Object>> list(String userId) {
        return joins.listByUser(userId);
    }
}
