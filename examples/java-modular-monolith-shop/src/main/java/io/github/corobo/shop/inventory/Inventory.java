package io.github.corobo.shop.inventory;

import java.util.Map;

/**
 * What other modules may ask of the inventory.
 */
public interface Inventory {

    /**
     * Reserves the given quantity of each SKU, all or nothing.
     *
     * @return {@code false} when some SKU does not have enough stock; nothing is reserved then
     */
    boolean reserve(Map<String, Integer> quantitiesBySku);
}
