package io.github.corobo.shop.inventory.features.getstock;

record StockLevel(String sku, int onHand, int reserved, int available) {
}
