package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import io.github.corobo.shop.orders.application.port.in.GetOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderCommand;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderUseCase;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.api.OrdersApi;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.OrderLineBody;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.OrderResponse;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.PlaceOrderRequest;
import java.net.URI;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for orders, implementing the interface generated from the module's OpenAPI contract.
 */
@RestController
class OrderController implements OrdersApi {

    private final PlaceOrderUseCase placeOrder;
    private final GetOrderUseCase getOrder;

    OrderController(PlaceOrderUseCase placeOrder, GetOrderUseCase getOrder) {
        this.placeOrder = placeOrder;
        this.getOrder = getOrder;
    }

    @Override
    public ResponseEntity<OrderResponse> placeOrder(PlaceOrderRequest request) {
        var id = placeOrder.place(new PlaceOrderCommand(request.customerId(), request.lines().stream()
                .map(line -> new OrderLine(line.sku(), line.quantity(), line.unitPriceCents()))
                .toList()));
        return ResponseEntity.created(URI.create("/orders/" + id.value())).body(toResponse(getOrder.get(id)));
    }

    @Override
    public ResponseEntity<OrderResponse> getOrder(UUID id) {
        return ResponseEntity.ok(toResponse(getOrder.get(new OrderId(id))));
    }

    private static OrderResponse toResponse(Order order) {
        return new OrderResponse(order.id().value(), order.customerId(), order.totalCents(),
                order.placedAt().atOffset(ZoneOffset.UTC),
                order.lines().stream()
                        .map(line -> new OrderLineBody(line.sku(), line.quantity(), line.unitPriceCents()))
                        .toList());
    }
}
