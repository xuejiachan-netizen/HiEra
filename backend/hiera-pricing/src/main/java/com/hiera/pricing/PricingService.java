package com.hiera.pricing;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.data.entity.Price;
import com.hiera.data.entity.PriceSnapshot;
import com.hiera.data.mapper.PriceMapper;
import com.hiera.data.mapper.PriceSnapshotMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Pricing owns active prices and immutable price snapshots. Catalog never stores price. */
@Service
public class PricingService {

    private final PriceMapper prices;
    private final PriceSnapshotMapper snapshots;

    public PricingService(PriceMapper prices, PriceSnapshotMapper snapshots) {
        this.prices = prices;
        this.snapshots = snapshots;
    }

    public String setPrice(String skuId, BigDecimal amount, String currency, String memberLevel) {
        String level = memberLevel == null ? "STANDARD" : memberLevel;
        String ccy = currency == null ? "CNY" : currency.toUpperCase();
        Instant now = Instant.now();
        Price current = prices.selectOne(new LambdaQueryWrapper<Price>()
                .select(Price::getId)
                .eq(Price::getSkuId, skuId)
                .eq(Price::getMemberLevel, level)
                .isNull(Price::getValidTo)
                .last("LIMIT 1"));
        if (current != null) {
            Price close = new Price();
            close.setId(current.getId());
            close.setValidTo(now);
            prices.updateById(close);
        }
        Price row = new Price();
        String id = UUID.randomUUID().toString();
        row.setId(id);
        row.setSkuId(skuId);
        row.setMemberLevel(level);
        row.setAmount(amount);
        row.setCurrency(ccy);
        row.setValidFrom(now.minusSeconds(1));
        row.setCreatedAt(now);
        prices.insert(row);
        return id;
    }

    public PriceQuote quote(String skuId, String memberLevel, Instant at) {
        String level = memberLevel == null ? "STANDARD" : memberLevel;
        Price row = prices.selectOne(new LambdaQueryWrapper<Price>()
                .eq(Price::getSkuId, skuId)
                .eq(Price::getMemberLevel, level)
                .le(Price::getValidFrom, at)
                .and(w -> w.isNull(Price::getValidTo).or().gt(Price::getValidTo, at))
                .orderByDesc(Price::getValidFrom)
                .last("LIMIT 1"));
        if (row == null) throw new HieraException(ErrorCode.NOT_FOUND, "No active price for SKU: " + skuId);
        return new PriceQuote(row.getId(), row.getAmount(), row.getCurrency());
    }

    public String snapshot(String skuId, String priceId, BigDecimal amount, String currency) {
        PriceSnapshot row = new PriceSnapshot();
        String id = UUID.randomUUID().toString();
        row.setId(id);
        row.setSkuId(skuId);
        row.setPriceId(priceId);
        row.setAmount(amount);
        row.setCurrency(currency);
        row.setCreatedAt(Instant.now());
        snapshots.insert(row);
        return id;
    }

    public record PriceQuote(String priceId, BigDecimal amount, String currency) {
    }
}
