package io.github.corobo.shop.inventory.features.getstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import io.github.corobo.shop.inventory.shared.stock.StockItemNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(GetStockEndpoint.class)
class GetStockEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    GetStockHandler handler;

    @Test
    void answersWithTheStockOfTheSku() {
        given(handler.get("MUG-1")).willReturn(new StockLevel("MUG-1", 5, 2, 3));

        assertThat(mvc.get().uri("/stock/MUG-1")).hasStatusOk().bodyJson().extractingPath("$.reserved").isEqualTo(2);
    }

    @Test
    void answersNotFoundAsAProblem() {
        given(handler.get("MUG-1")).willThrow(new StockItemNotFoundException("MUG-1"));

        assertThat(mvc.get().uri("/stock/MUG-1")).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void rejectsASkuLongerThanTheContractAllowsAsAProblem() {
        assertThat(mvc.get().uri("/stock/{sku}", "X".repeat(65)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 400, "title": "Invalid request", "detail": "getStock.sku: size must be between 1 and 64"}
                        """);
    }
}
