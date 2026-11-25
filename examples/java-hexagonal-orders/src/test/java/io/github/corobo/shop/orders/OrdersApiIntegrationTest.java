package io.github.corobo.shop.orders;

import static org.assertj.core.api.Assertions.assertThat;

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
 * Goes through the whole stack: HTTP, use cases with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class OrdersApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void placesReadsAndCancelsAnOrder() {
        var placed = mvc.post().uri("/orders").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "lines": [{"sku": "MUG-1", "quantity": 2, "unitPriceCents": 1200}]}
                """.formatted(UUID.randomUUID())).exchange();
        assertThat(placed).hasStatus(HttpStatus.CREATED);
        var location = placed.getResponse().getHeader("Location");

        assertThat(mvc.get().uri(location)).hasStatusOk().bodyJson().extractingPath("$.totalCents").isEqualTo(2400);

        assertThat(mvc.post().uri(location + "/cancellation")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.post().uri(location + "/cancellation")).hasStatus(HttpStatus.CONFLICT);
        assertThat(mvc.get().uri(location)).bodyJson().extractingPath("$.status").isEqualTo("CANCELLED");
    }
}
