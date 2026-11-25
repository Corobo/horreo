package io.github.corobo.shop.orders.domain;

public class OutOfStockException extends RuntimeException {

    public OutOfStockException() {
        super("Some of the ordered items are out of stock");
    }
}
