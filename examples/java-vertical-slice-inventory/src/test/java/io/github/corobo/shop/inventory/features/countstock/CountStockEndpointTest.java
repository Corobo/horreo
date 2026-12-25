package io.github.corobo.shop.inventory.features.countstock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import io.github.corobo.shop.inventory.shared.validation.InvalidValueException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(CountStockEndpoint.class)
class CountStockEndpointTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    CountStockHandler handler;

    @Test
    void answersWithTheStockAfterTheCount() {
        given(handler.count("MUG-1", 5)).willReturn(new CountedStock("MUG-1", 5, 2, 3));

        assertThat(mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatusOk().bodyJson().extractingPath("$.available").isEqualTo(3);
    }

    @Test
    void rejectsANegativeCountAsAProblem() {
        assertThat(mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": -1}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersACountBelowTheReservedUnitsAsAProblem() {
        given(handler.count("MUG-1", 1)).willThrow(new InvalidValueException("MUG-1 has 2 units reserved"));

        assertThat(mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 1}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void anErrorOfTheServiceIsNotTheClientsFault() {
        given(handler.count("MUG-1", 5)).willThrow(new IllegalArgumentException("a wrong address"));

        var result = mvc.put().uri("/stock/MUG-1").contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}")
                .exchange();

        assertThat(result.getUnresolvedException()).hasMessageContaining("a wrong address");
    }

    @Test
    void rejectsASkuLongerThanTheContractAllowsAsAProblem() {
        assertThat(mvc.put().uri("/stock/{sku}", "X".repeat(65)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"onHand\": 5}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("countStock.sku: size must be between 1 and 64");
    }
}
