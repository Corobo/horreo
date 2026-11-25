package io.github.corobo.shop.orders.application.port.in;

import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;

public interface GetOrderUseCase {

    Order get(OrderId id);
}
