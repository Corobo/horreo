package io.github.corobo.shop.inventory.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.inventory.application.InMemoryStockRepository;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReserveStockServiceTest {

    private final InMemoryStockRepository stock = new InMemoryStockRepository();
    private final ReserveStockService service = new ReserveStockService(stock);

    @BeforeEach
    void countStock() {
        var count = new CountStockService(stock);
        count.count("MUG-1", 5);
        count.count("PEN-1", 1);
    }

    @Test
    void reservesEverySku() {
        assertThat(service.reserve(Map.of("MUG-1", 2, "PEN-1", 1))).isTrue();

        assertThat(stock.findBySku("MUG-1").orElseThrow().available()).isEqualTo(3);
        assertThat(stock.findBySku("PEN-1").orElseThrow().available()).isZero();
    }

    @Test
    void reservesNothingWhenOneSkuIsShort() {
        assertThat(service.reserve(Map.of("MUG-1", 2, "PEN-1", 2))).isFalse();

        assertThat(stock.findBySku("MUG-1").orElseThrow().available()).isEqualTo(5);
    }

    @Test
    void reservesNothingForAnUnknownSku() {
        assertThat(service.reserve(Map.of("CUP-1", 1))).isFalse();
    }
}
