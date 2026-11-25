package io.github.corobo.shop.inventory.features.countstock;

record CountedStock(String sku, int onHand, int reserved, int available) {
}
