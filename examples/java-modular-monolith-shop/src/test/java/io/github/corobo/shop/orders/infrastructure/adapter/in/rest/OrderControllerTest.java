package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import io.github.corobo.shop.orders.application.port.in.GetOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.PlaceOrderUseCase;
import io.github.corobo.shop.orders.domain.InvalidValueException;
import io.github.corobo.shop.orders.domain.Order;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderLine;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import io.github.corobo.shop.orders.domain.OutOfStockException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import io.github.corobo.shop.shared.security.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(OrderController.class)
@Import(SecurityConfiguration.class)
class OrderControllerTest {

    private static final String BODY = """
            {"customerId": "%s", "lines": [{"sku": "MUG-1", "quantity": 2, "unitPriceCents": 1200}]}
            """.formatted(UUID.randomUUID());

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    PlaceOrderUseCase placeOrder;

    @MockitoBean
    GetOrderUseCase getOrder;

    @Test
    void answersAPlacedOrderWithItsLocation() {
        var order = Order.place(OrderId.newId(), UUID.randomUUID(), List.of(new OrderLine("MUG-1", 2, 1200)),
                Instant.parse("2026-11-25T10:00:00Z"));
        given(placeOrder.place(any())).willReturn(order.id());
        given(getOrder.get(order.id())).willReturn(order);

        assertThat(mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/orders/" + order.id())
                .bodyJson().extractingPath("$.totalCents").isEqualTo(2400);
    }

    @Test
    void answersAnOrderWithoutStockAsAConflict() {
        given(placeOrder.place(any())).willThrow(new OutOfStockException());

        assertThat(mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .hasStatus(HttpStatus.CONFLICT).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Out of stock");
    }

    @Test
    void answersAnOrderWithoutLinesAsABadRequest() {
        assertThat(mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerId\": \"%s\", \"lines\": []}".formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATextWithTheCharacterZero() {
        assertThat(mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                .content(BODY.replace("MUG-1", "MUG\\u0000-1")))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(placeOrder).shouldHaveNoInteractions();
    }

    @Test
    void answersAValueTheModelRefusesAsAProblem() {
        given(placeOrder.place(any())).willThrow(new InvalidValueException("an order has one line per sku"));

        assertThat(mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("an order has one line per sku");
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        given(placeOrder.place(any())).willThrow(new IllegalArgumentException("a wrong address"));

        var result = mvc.post().uri("/orders").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(BODY)
                .exchange();

        assertThat(result.getUnresolvedException()).hasMessageContaining("a wrong address");
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = OrderId.newId();
        given(getOrder.get(id)).willThrow(new OrderNotFoundException(id));

        assertThat(mvc.get().uri("/orders/{id}", id.value()).with(jwt())).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
