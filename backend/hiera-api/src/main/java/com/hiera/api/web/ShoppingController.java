package com.hiera.api.web;

import com.hiera.cart.CartService;
import com.hiera.checkout.CheckoutService;
import com.hiera.common.error.ErrorCode;
import com.hiera.common.error.HieraException;
import com.hiera.inventory.InventoryService;
import com.hiera.platform.api.UserContext;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1")
public class ShoppingController {

    private final CartService cart;
    private final CheckoutService checkout;
    private final InventoryService inventory;

    public ShoppingController(CartService cart, CheckoutService checkout, InventoryService inventory) {
        this.cart = cart;
        this.checkout = checkout;
        this.inventory = inventory;
    }

    public record CartItemRequest(String skuId, int quantity) {
    }

    public record SelectionRequest(boolean selected) {
    }

    @PostMapping("/cart/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> addItem(@RequestBody CartItemRequest body) {
        cart.addItem(UserContext.userId(), body.skuId(), body.quantity());
        return Map.of("userId", UserContext.userId(), "skuId", body.skuId());
    }

    @GetMapping("/cart/items")
    public List<Map<String, Object>> listCart() {
        return cart.list(UserContext.userId());
    }

    @PostMapping("/cart/items/{skuId}/quantity")
    public Map<String, Object> setQuantity(@PathVariable String skuId, @RequestParam int quantity) {
        cart.updateQuantity(UserContext.userId(), skuId, quantity);
        return Map.of("skuId", skuId, "quantity", quantity);
    }

    @PostMapping("/cart/items/{skuId}/selection")
    public Map<String, Object> setSelection(@PathVariable String skuId, @RequestBody SelectionRequest body) {
        cart.setSelected(UserContext.userId(), skuId, body.selected());
        return Map.of("skuId", skuId, "selected", body.selected());
    }

    @DeleteMapping("/cart/items/{skuId}")
    public Map<String, Object> removeItem(@PathVariable String skuId) {
        cart.updateQuantity(UserContext.userId(), skuId, 0);
        return Map.of("skuId", skuId, "removed", true);
    }

    @GetMapping("/checkout/quote")
    public CheckoutService.Quote quote(@RequestParam(required = false) String memberLevel) {
        return checkout.quote(UserContext.userId(), memberLevel);
    }

    @PostMapping("/inventory/{skuId}/stock")
    public Map<String, Object> setStock(@PathVariable String skuId, @RequestBody InventoryController.StockRequest body) {
        inventory.setStock(skuId, body.saleLimit(), body.available());
        return Map.of("skuId", skuId, "saleLimit", body.saleLimit(), "available", body.available());
    }
}
