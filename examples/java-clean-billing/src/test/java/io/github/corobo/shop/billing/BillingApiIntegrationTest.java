package io.github.corobo.shop.billing;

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
 * Goes through the whole stack: HTTP, the use cases with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BillingApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void issuesAnInvoiceAndPaysItOnce() {
        var issued = mvc.post().uri("/invoices").contentType(MediaType.APPLICATION_JSON).content("""
                {"customerId": "%s", "amount": 1250, "currency": "EUR"}
                """.formatted(UUID.randomUUID())).exchange();
        assertThat(issued).hasStatus(HttpStatus.CREATED);
        var location = issued.getResponse().getHeader("Location");

        assertThat(mvc.post().uri(location + "/payment")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.post().uri(location + "/payment")).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void answersNotFoundWhenPayingAnUnknownInvoice() {
        assertThat(mvc.post().uri("/invoices/{id}/payment", UUID.randomUUID())).hasStatus(HttpStatus.NOT_FOUND);
    }
}
