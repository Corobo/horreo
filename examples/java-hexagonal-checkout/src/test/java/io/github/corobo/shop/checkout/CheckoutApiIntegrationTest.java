package io.github.corobo.shop.checkout;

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
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Goes through the whole stack: HTTP, the use cases with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CheckoutApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void placesAndCancelsACheckoutOnce() {
        var placed = mvc.post().uri("/checkouts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"customerId": "%s", "lines": [
                          {"productId": "%s", "quantity": 2, "unitPriceMinor": 1200, "currency": "EUR"}]}
                        """.formatted(UUID.randomUUID(), UUID.randomUUID()))
                .exchange();
        assertThat(placed).hasStatus(HttpStatus.CREATED).containsHeader("Location");
        var location = placed.getResponse().getHeader("Location");

        assertThat(cancel(location)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(cancel(location)).hasStatus(HttpStatus.CONFLICT);
    }

    private MvcTestResult cancel(String location) {
        return mvc.post().uri(location + "/cancellation").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"reason": "Changed my mind"}
                        """)
                .exchange();
    }
}
