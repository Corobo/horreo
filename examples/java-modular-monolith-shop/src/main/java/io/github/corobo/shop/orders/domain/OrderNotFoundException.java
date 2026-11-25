package io.github.corobo.shop.orders.domain;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(OrderId id) {
        super("Order %s does not exist".formatted(id));
    }
}
