package io.github.corobo.shop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Goes through the whole stack: HTTP, services with their transactions, and PostgreSQL.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ProductsApiIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void createsAProductAndChangesItsPrice() {
        var created = mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Mug", "priceCents": 1200}
                """).exchange();
        assertThat(created).hasStatus(HttpStatus.CREATED);
        var location = created.getResponse().getHeader("Location");

        assertThat(mvc.put().uri(location + "/price").contentType(MediaType.APPLICATION_JSON).content("""
                {"priceCents": 900}
                """)).hasStatusOk();
        assertThat(mvc.get().uri(location)).hasStatusOk().bodyJson().extractingPath("$.priceCents").isEqualTo(900);
    }
}
