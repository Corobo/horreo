package io.github.corobo.shop.inventory.shared.stock;

public class StockItemNotFoundException extends RuntimeException {

    public StockItemNotFoundException(String sku) {
        super("No stock is tracked for %s".formatted(sku));
    }
}
