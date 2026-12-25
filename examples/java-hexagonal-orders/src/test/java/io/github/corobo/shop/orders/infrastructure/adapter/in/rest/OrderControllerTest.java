package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

import io.github.corobo.shop.orders.application.port.in.command.CancelOrderCommand;
import io.github.corobo.shop.orders.application.port.in.command.CancelOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.command.PlaceOrderUseCase;
import io.github.corobo.shop.orders.application.port.in.query.GetOrderQuery;
import io.github.corobo.shop.orders.application.port.in.query.OrderView;
import io.github.corobo.shop.orders.domain.InvalidValueException;
import io.github.corobo.shop.orders.domain.OrderAlreadyCancelledException;
import io.github.corobo.shop.orders.domain.OrderId;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    PlaceOrderUseCase placeOrder;

    @MockitoBean
    CancelOrderUseCase cancelOrder;

    @MockitoBean
    GetOrderQuery getOrder;

    @Test
    void placesAnOrder() {
        var view = view();
        given(placeOrder.place(any())).willReturn(new OrderId(view.id()));
        given(getOrder.get(view.id())).willReturn(Optional.of(view));

        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [{"sku": "MUG-1", "quantity": 2, "unitPriceCents": 1200}]}
                        """.formatted(view.customerId())))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/orders/" + view.id())
                .bodyJson().extractingPath("$.status").isEqualTo("PENDING");
    }

    @Test
    void rejectsAnOrderWithoutLinesAsAProblem() {
        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": []}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATextWithTheCharacterZero() {
        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [{"sku": "MUG\\u0000-1", "quantity": 2, "unitPriceCents": 1200}]}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(placeOrder).shouldHaveNoInteractions();
    }

    @Test
    void answersAValueTheModelRefusesAsAProblem() {
        given(placeOrder.place(any())).willThrow(new InvalidValueException("An order needs at least one line"));

        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [{"sku": "MUG-1", "quantity": 2, "unitPriceCents": 1200}]}
                        """.formatted(UUID.randomUUID())))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        given(placeOrder.place(any())).willThrow(new IllegalArgumentException("a wrong address"));

        var result = mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "lines": [{"sku": "MUG-1", "quantity": 2, "unitPriceCents": 1200}]}
                """.formatted(UUID.randomUUID())).exchange();

        assertThat(result.getUnresolvedException()).hasMessageContaining("a wrong address");
    }

    @Test
    void returnsAnOrder() {
        var view = view();
        given(getOrder.get(view.id())).willReturn(Optional.of(view));

        assertThat(mvc.get().uri("/orders/{id}", view.id()))
                .hasStatusOk()
                .bodyJson().extractingPath("$.totalCents").isEqualTo(2400);
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        given(getOrder.get(id)).willReturn(Optional.empty());

        assertThat(mvc.get().uri("/orders/{id}", id))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Order not found");
    }

    @Test
    void cancelsAnOrder() {
        assertThat(mvc.post().uri("/orders/{id}/cancellation", UUID.randomUUID()))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersConflictWhenTheOrderIsAlreadyCancelled() {
        var id = new OrderId(UUID.randomUUID());
        willThrow(new OrderAlreadyCancelledException(id)).given(cancelOrder).cancel(new CancelOrderCommand(id));

        assertThat(mvc.post().uri("/orders/{id}/cancellation", id.value()))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void cancelsAnOrderForARequestThatAcceptsOnlyJson() {
        assertThat(mvc.post().uri("/orders/{id}/cancellation", UUID.randomUUID()).accept(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.NO_CONTENT);
    }

    @Test
    void answersNotFoundAsAProblemToARequestThatAcceptsOnlyJson() {
        var id = new OrderId(UUID.randomUUID());
        willThrow(new OrderNotFoundException(id)).given(cancelOrder).cancel(new CancelOrderCommand(id));

        assertThat(mvc.post().uri("/orders/{id}/cancellation", id.value()).accept(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Order not found");
    }

    @Test
    void answersConflictAsAProblemToARequestThatAcceptsOnlyJson() {
        var id = new OrderId(UUID.randomUUID());
        willThrow(new OrderAlreadyCancelledException(id)).given(cancelOrder).cancel(new CancelOrderCommand(id));

        assertThat(mvc.post().uri("/orders/{id}/cancellation", id.value()).accept(MediaType.APPLICATION_JSON))
                .hasStatus(HttpStatus.CONFLICT)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Order already cancelled");
    }

    private static OrderView view() {
        return new OrderView(UUID.randomUUID(), UUID.randomUUID(), "PENDING", 2400, Instant.now(),
                List.of(new OrderView.Line("MUG-1", 2, 1200)));
    }
}
