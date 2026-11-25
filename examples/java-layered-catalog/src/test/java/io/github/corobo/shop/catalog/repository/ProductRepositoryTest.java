package io.github.corobo.shop.catalog.repository;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.corobo.shop.catalog.TestcontainersConfiguration;
import io.github.corobo.shop.catalog.model.Product;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class ProductRepositoryTest {

    @Autowired
    ProductRepository products;

    @Test
    void storesAndLoadsAProduct() {
        var product = new Product(UUID.randomUUID(), "Mug", 1200);
        products.saveAndFlush(product);

        assertThat(products.findById(product.getId())).get()
                .extracting(Product::getName).isEqualTo("Mug");
    }
}
