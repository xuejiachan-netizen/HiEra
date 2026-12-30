package com.hiera.checkout;

import com.hiera.cart.CartService;
import com.hiera.catalog.CatalogService;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.pricing.PricingService;
import com.hiera.promotion.PromotionService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Recomputes every price, discount and freight on the server; never trusts client-supplied money. */
@Service
public class CheckoutService {

    private static final BigDecimal FREE_FREIGHT_THRESHOLD = new BigDecimal("99.00");
    private static final BigDecimal FREIGHT = new BigDecimal("8.00");

    private final CartService cart;
    private final CatalogService catalog;
    private final PricingService pricing;
    private final PromotionService promotions;

    public CheckoutService(CartService cart, CatalogService catalog,
                           PricingService pricing, PromotionService promotions) {
        this.cart = cart;
        this.catalog = catalog;
        this.pricing = pricing;
        this.promotions = promotions;
    }

    public Quote quote(String userId, String memberLevel) {
        Instant at = Instant.now();
        List<Map<String, Object>> selected = cart.list(userId).stream()
                .filter(row -> Boolean.TRUE.equals(row.get("selected")))
                .toList();
        if (selected.isEmpty()) {
            throw new HieraException(ErrorCode.INVALID_REQUEST, "No selected cart items");
        }
        List<Line> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var row : selected) {
            String skuId = (String) row.get("sku_id");
            int quantity = ((Number) row.get("quantity")).intValue();
            catalog.requireActiveSku(skuId);
            PricingService.PriceQuote price = pricing.quote(skuId, memberLevel, at);
            BigDecimal lineTotal = price.amount().multiply(BigDecimal.valueOf(quantity));
            lines.add(new Line(skuId, quantity, price.priceId(), price.amount(), lineTotal, price.currency()));
            subtotal = subtotal.add(lineTotal);
        }
        BigDecimal discount = promotions.bestDiscount(userId, subtotal, at);
        BigDecimal payable = subtotal.subtract(discount);
        BigDecimal freight = payable.compareTo(FREE_FREIGHT_THRESHOLD) >= 0 ? BigDecimal.ZERO : FREIGHT;
        payable = payable.add(freight);
        return new Quote(userId, lines, subtotal, discount, freight, payable, "CNY", at);
    }

    public record Line(String skuId, int quantity, String priceId, BigDecimal unitPrice,
                       BigDecimal subtotal, String currency) {
    }

    public record Quote(String userId, List<Line> lines, BigDecimal subtotal, BigDecimal discount,
                        BigDecimal freight, BigDecimal payable, String currency, Instant quotedAt) {
    }
}
