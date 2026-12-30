package com.hiera.api.web;

import com.hiera.catalog.CatalogService;
import com.hiera.pricing.PricingService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/catalog")
public class CatalogController {

    private final CatalogService catalog;
    private final PricingService pricing;

    public CatalogController(CatalogService catalog, PricingService pricing) {
        this.catalog = catalog;
        this.pricing = pricing;
    }

    @GetMapping("/skus")
    public List<Map<String, Object>> listSkus() {
        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Map<String, Object> sku : catalog.listActiveSkus()) {
            var row = new java.util.LinkedHashMap<>(sku);
            try {
                var price = pricing.quote((String) sku.get("id"), "STANDARD", java.time.Instant.now());
                row.put("price", price.amount());
                row.put("currency", price.currency());
            } catch (Exception ignored) {
                row.put("price", null);
            }
            result.add(row);
        }
        return result;
    }

    public record CreateCategoryRequest(String parentId, String name) {
    }

    public record CreateSpuRequest(String categoryId, String brandId, String title, String description) {
    }

    public record CreateSkuRequest(String spuId, String skuCode, String attributes) {
    }

    public record SetPriceRequest(String skuId, BigDecimal amount, String currency, String memberLevel) {
    }

    public record SetStockRequest(String skuId, long saleLimit, long available) {
    }

    public record StatusRequest(String status) {
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createCategory(@RequestBody CreateCategoryRequest body) {
        return Map.of("id", catalog.createCategory(body.parentId(), body.name()));
    }

    @PostMapping("/spus")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createSpu(@RequestBody CreateSpuRequest body) {
        return Map.of("id", catalog.createSpu(body.categoryId(), body.brandId(), body.title(), body.description()));
    }

    @PostMapping("/skus")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createSku(@RequestBody CreateSkuRequest body) {
        return Map.of("id", catalog.createSku(body.spuId(), body.skuCode(), body.attributes()));
    }

    @PostMapping("/skus/{id}/status")
    public Map<String, String> setSkuStatus(@org.springframework.web.bind.annotation.PathVariable String id,
                                           @RequestBody StatusRequest body) {
        catalog.setSkuStatus(id, body.status());
        return Map.of("id", id, "status", body.status());
    }

    @PostMapping("/prices")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> setPrice(@RequestBody SetPriceRequest body) {
        return Map.of("id", pricing.setPrice(body.skuId(), body.amount(), body.currency(), body.memberLevel()));
    }

    @GetMapping("/prices")
    public PricingService.PriceQuote getPrice(@RequestParam String skuId,
                                              @RequestParam(required = false) String memberLevel) {
        return pricing.quote(skuId, memberLevel, java.time.Instant.now());
    }
}
