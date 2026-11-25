package io.github.corobo.shop.catalog.service;

import io.github.corobo.shop.catalog.exception.ProductNotFoundException;
import io.github.corobo.shop.catalog.model.Product;
import io.github.corobo.shop.catalog.repository.ProductRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates and reads products.
 */
@Service
public class ProductService {

    private final ProductRepository products;

    public ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional
    public Product create(String name, long priceCents) {
        return products.save(new Product(UUID.randomUUID(), name, priceCents));
    }

    @Transactional
    public Product changePrice(UUID id, long priceCents) {
        var product = get(id);
        product.changePrice(priceCents);
        return product;
    }

    @Transactional(readOnly = true)
    public Product get(UUID id) {
        return products.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
