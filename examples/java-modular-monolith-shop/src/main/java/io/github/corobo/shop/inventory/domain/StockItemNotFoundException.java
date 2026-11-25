package io.github.corobo.shop.inventory.domain;

public class StockItemNotFoundException extends RuntimeException {

    public StockItemNotFoundException(String sku) {
        super("No stock is tracked for %s".formatted(sku));
    }
}
