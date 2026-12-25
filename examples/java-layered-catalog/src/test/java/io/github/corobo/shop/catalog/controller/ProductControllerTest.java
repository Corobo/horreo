package io.github.corobo.shop.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import io.github.corobo.shop.catalog.exception.ProductNotFoundException;
import io.github.corobo.shop.catalog.model.InvalidValueException;
import io.github.corobo.shop.catalog.model.Product;
import io.github.corobo.shop.catalog.service.ProductService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    ProductService products;

    @Test
    void createsAProduct() {
        var product = new Product(UUID.randomUUID(), "Mug", 1200);
        given(products.create("Mug", 1200)).willReturn(product);

        assertThat(mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "Mug", "priceCents": 1200}
                                """))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/products/" + product.getId())
                .bodyJson().extractingPath("$.name").isEqualTo("Mug");
    }

    @Test
    void rejectsAnInvalidBodyAsAProblem() {
        assertThat(mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name": "", "priceCents": -1}
                                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void refusesATextWithTheCharacterZero() {
        assertThat(mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Mu\\u0000g", "priceCents": 1200}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(products).shouldHaveNoInteractions();
    }

    @Test
    void answersAValueTheModelRefusesAsAProblem() {
        given(products.create(any(), anyLong()))
                .willThrow(new InvalidValueException("A product name has 1 to 120 characters"));

        assertThat(mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": " ", "priceCents": 1200}
                """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        given(products.create(any(), anyLong())).willThrow(new IllegalArgumentException("a wrong address"));

        var result = mvc.post().uri("/products").contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Mug", "priceCents": 1200}
                """).exchange();

        assertThat(result.getUnresolvedException()).hasMessageContaining("a wrong address");
    }

    @Test
    void returnsAProduct() {
        var product = new Product(UUID.randomUUID(), "Mug", 1200);
        given(products.get(product.getId())).willReturn(product);

        assertThat(mvc.get().uri("/products/{id}", product.getId()))
                .hasStatusOk()
                .bodyJson().extractingPath("$.priceCents").isEqualTo(1200);
    }

    @Test
    void answersNotFoundAsAProblem() {
        var id = UUID.randomUUID();
        given(products.get(id)).willThrow(new ProductNotFoundException(id));

        assertThat(mvc.get().uri("/products/{id}", id))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Product not found");
    }

    @Test
    void changesThePrice() {
        var product = new Product(UUID.randomUUID(), "Mug", 900);
        given(products.changePrice(product.getId(), 900)).willReturn(product);

        assertThat(mvc.put().uri("/products/{id}/price", product.getId()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"priceCents": 900}
                                """))
                .hasStatusOk();
    }
}
