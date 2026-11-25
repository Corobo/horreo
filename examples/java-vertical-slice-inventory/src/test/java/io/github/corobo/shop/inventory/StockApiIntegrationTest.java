package io.github.corobo.shop.inventory;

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
 * Goes through the whole stack: HTTP, handlers with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class StockApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void countsAndReadsTheStockOfASku() {
        var sku = "MUG-" + UUID.randomUUID();
        assertThat(mvc.get().uri("/stock/{sku}", sku)).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);

        assertThat(mvc.put().uri("/stock/{sku}", sku).contentType(MediaType.APPLICATION_JSON)
                .content("{\"onHand\": 5}")).hasStatusOk().bodyJson().extractingPath("$.available").isEqualTo(5);
        assertThat(mvc.get().uri("/stock/{sku}", sku)).hasStatusOk().bodyJson().extractingPath("$.onHand")
                .isEqualTo(5);

        assertThat(mvc.put().uri("/stock/{sku}", sku).contentType(MediaType.APPLICATION_JSON)
                .content("{\"onHand\": -1}")).hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }
}
