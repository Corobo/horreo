package io.github.corobo.shop.inventory.application.port.in;

/**
 * Records the result of counting the units of a SKU on hand.
 */
public interface CountStockUseCase {

    void count(String sku, int unitsOnHand);
}
