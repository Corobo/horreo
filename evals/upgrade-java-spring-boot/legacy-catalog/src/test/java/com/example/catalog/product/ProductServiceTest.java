package com.example.catalog.product;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.junit4.SpringRunner;

@RunWith(SpringRunner.class)
@DataJpaTest
public class ProductServiceTest {

    @Autowired
    private ProductRepository products;

    private ProductService service;

    @Before
    public void setUp() {
        service = new ProductService(products);
    }

    @Test
    public void createsAndLoadsAProduct() {
        CreateProductRequest request = new CreateProductRequest();
        request.setSku("SKU-1");
        request.setName("Lamp");
        request.setPrice(new BigDecimal("19.90"));

        Product created = service.create(request);

        assertThat(service.get(created.getId()).getName()).isEqualTo("Lamp");
        assertThat(products.findBySku("SKU-1")).isNotNull();
    }

    @Test(expected = ProductNotFoundException.class)
    public void refusesAnUnknownProduct() {
        service.get(42L);
    }
}
