package io.github.corobo.shop.inventory.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import io.github.corobo.shop.inventory.application.port.in.CountStockUseCase;
import io.github.corobo.shop.inventory.application.port.in.GetStockUseCase;
import io.github.corobo.shop.inventory.domain.StockItem;
import io.github.corobo.shop.inventory.domain.StockItemNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(StockController.class)
class StockControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    CountStockUseCase countStock;

    @MockitoBean
    GetStockUseCase getStock;

    @Test
    void recordsACountAndAnswersWithTheStock() {
        given(getStock.get("MUG-1")).willReturn(StockItem.restore("MUG-1", 5, 2));

        assertThat(mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatusOk().bodyJson().extractingPath("$.available").isEqualTo(3);
        then(countStock).should().count("MUG-1", 5);
    }

    @Test
    void rejectsANegativeCountAsAProblem() {
        assertThat(mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": -1}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersNotFoundAsAProblem() {
        given(getStock.get("MUG-1")).willThrow(new StockItemNotFoundException("MUG-1"));

        assertThat(mvc.get().uri("/stock/MUG-1")).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Stock item not found");
    }
}
