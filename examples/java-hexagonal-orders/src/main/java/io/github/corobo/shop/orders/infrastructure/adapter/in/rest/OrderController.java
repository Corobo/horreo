package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import io.github.corobo.shop.orders.application.port.in.command.CancelOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.CancelOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.query.GetOrderQuery;
import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import io.github.corobo.shop.orders.domain.CustomerId;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.api.OrdersApi;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.OrderLine;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.OrderResponse;
import io.github.corobo.shop.orders.infrastructure.adapter.in.rest.model.PlaceOrderRequest;
import java.net.URI;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for orders, implementing the interface generated from the OpenAPI contract.
 */
@RestController
class OrderController implements OrdersApi {

    private final PlaceOrderUseCase placeOrder;
    private final CancelOrderUseCase cancelOrder;
    private final GetOrderQuery getOrder;

    OrderController(PlaceOrderUseCase placeOrder, CancelOrderUseCase cancelOrder, GetOrderQuery getOrder) {
        this.placeOrder = placeOrder;
        this.cancelOrder = cancelOrder;
        this.getOrder = getOrder;
    }

    @Override
    public ResponseEntity<OrderResponse> placeOrder(PlaceOrderRequest request) {
        var id = placeOrder.place(new PlaceOrderCommand(new CustomerId(request.customerId()),
                request.lines().stream()
                        .map(line -> new io.github.corobo.shop.orders.domain.OrderLine(line.sku(), line.quantity(), line.unitPriceCents()))
                        .toList()));
        return ResponseEntity.created(URI.create("/orders/" + id.value())).body(find(id.value()));
    }

    @Override
    public ResponseEntity<OrderResponse> getOrder(UUID id) {
        return ResponseEntity.ok(find(id));
    }

    @Override
    public ResponseEntity<Void> cancelOrder(UUID id) {
        cancelOrder.cancel(new CancelOrderCommand(new OrderId(id)));
        return ResponseEntity.noContent().build();
    }

    private OrderResponse find(UUID id) {
        return getOrder.get(id).map(OrderController::toResponse)
                .orElseThrow(() -> new OrderNotFoundException(new OrderId(id)));
    }

    private static OrderResponse toResponse(OrderView view) {
        return new OrderResponse(view.id(), view.customerId(), OrderResponse.StatusEnum.fromValue(view.status()),
                view.totalCents(), view.placedAt().atOffset(ZoneOffset.UTC),
                view.lines().stream()
                        .map(line -> new OrderLine(line.sku(), line.quantity(), line.unitPriceCents()))
                        .toList());
    }
}
