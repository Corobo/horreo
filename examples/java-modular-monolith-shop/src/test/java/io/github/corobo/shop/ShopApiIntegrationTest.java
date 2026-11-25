package io.github.corobo.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Goes through the three modules: HTTP, use cases with their transactions, events between modules and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ShopApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void placingAnOrderReservesStockAndRequestsItsPayment() {
        var sku = "MUG-" + UUID.randomUUID();
        assertThat(mvc.put().uri("/stock/{sku}", sku).contentType(MediaType.APPLICATION_JSON)
                .content("{\"onHand\": 5}")).hasStatusOk();

        var placed = mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "lines": [{"sku": "%s", "quantity": 2, "unitPriceCents": 1200}]}
                """.formatted(UUID.randomUUID(), sku)).exchange();
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        var orderId = placed.getResponse().getHeader("Location").substring("/orders/".length());

        assertThat(mvc.get().uri("/stock/{sku}", sku)).bodyJson().extractingPath("$.available").isEqualTo(3);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(mvc.get().uri("/payments/{orderId}", orderId))
                        .hasStatusOk().bodyJson().extractingPath("$.amountCents").isEqualTo(2400));
    }

    @Test
    void anOrderThatCannotBeServedIsRejectedAndReservesNothing() {
        var sku = "MUG-" + UUID.randomUUID();
        mvc.put().uri("/stock/{sku}", sku).contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 1}")
                .exchange();

        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "lines": [{"sku": "%s", "quantity": 2, "unitPriceCents": 1200}]}
                """.formatted(UUID.randomUUID(), sku)))
                .hasStatus(HttpStatus.CONFLICT).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.get().uri("/stock/{sku}", sku)).bodyJson().extractingPath("$.available").isEqualTo(1);
    }

    @Test
    void errorsNoModuleClaimsAreProblemsToo() {
        assertThat(mvc.get().uri("/nothing-here")).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(mvc.get().uri("/payments/{orderId}", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Payment not found");
        assertThat(mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
