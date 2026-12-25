package io.github.corobo.shop.inventory.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import io.github.corobo.shop.inventory.application.port.in.CountStockUseCase;
import io.github.corobo.shop.inventory.application.port.in.GetStockUseCase;
import io.github.corobo.shop.inventory.domain.InvalidValueException;
import io.github.corobo.shop.inventory.domain.StockItem;
import io.github.corobo.shop.inventory.domain.StockItemNotFoundException;
import io.github.corobo.shop.shared.security.SecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(StockController.class)
@Import(SecurityConfiguration.class)
class StockControllerTest {

    @Autowired
    MockMvcTester mvc;

    private static final SimpleGrantedAuthority MANAGER = new SimpleGrantedAuthority("ROLE_inventory-manager");

    @MockitoBean
    CountStockUseCase countStock;

    @MockitoBean
    GetStockUseCase getStock;

    @Test
    void recordsACountAndAnswersWithTheStock() {
        given(getStock.get("MUG-1")).willReturn(StockItem.restore("MUG-1", 5, 2));

        assertThat(mvc.put().uri("/stock/MUG-1").with(jwt().authorities(MANAGER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatusOk().bodyJson().extractingPath("$.available").isEqualTo(3);
        then(countStock).should().count("MUG-1", 5);
    }

    @Test
    void rejectsANegativeCountAsAProblem() {
        assertThat(mvc.put().uri("/stock/MUG-1").with(jwt().authorities(MANAGER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": -1}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void answersACountBelowTheReservedUnitsAsAProblem() {
        willThrow(new InvalidValueException("MUG-1 has 2 units reserved")).given(countStock).count("MUG-1", 1);

        assertThat(mvc.put().uri("/stock/MUG-1").with(jwt().authorities(MANAGER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 1}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("MUG-1 has 2 units reserved");
    }

    @Test
    void answersNotFoundAsAProblem() {
        given(getStock.get("MUG-1")).willThrow(new StockItemNotFoundException("MUG-1"));

        assertThat(mvc.get().uri("/stock/MUG-1").with(jwt())).hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.title").isEqualTo("Stock item not found");
    }

    @Test
    void rejectsASkuLongerThanTheContractAllowsAsAProblem() {
        assertThat(mvc.get().uri("/stock/{sku}", "X".repeat(65)).with(jwt()))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().isLenientlyEqualTo("""
                        {"status": 400, "title": "Invalid request", "detail": "getStock.sku: size must be between 1 and 64"}
                        """);
        then(getStock).shouldHaveNoInteractions();
    }

    @Test
    void rejectsACountOfASkuLongerThanTheContractAllowsAsAProblem() {
        assertThat(mvc.put().uri("/stock/{sku}", "X".repeat(65)).with(jwt().authorities(MANAGER))
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatus(HttpStatus.BAD_REQUEST).hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("countStock.sku: size must be between 1 and 64");
        then(countStock).shouldHaveNoInteractions();
    }

    @Test
    void refusesACountWithoutTheManagerRole() {
        assertThat(mvc.put().uri("/stock/MUG-1").with(jwt())
                .contentType(MediaType.APPLICATION_JSON).content("{\"onHand\": 5}"))
                .hasStatus(HttpStatus.FORBIDDEN).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        then(countStock).shouldHaveNoInteractions();
    }

    @Test
    void refusesARequestWithoutAToken() {
        var result = mvc.get().uri("/stock/MUG-1").exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result.getResponse().getHeader("WWW-Authenticate")).startsWith("Bearer");
    }
}
