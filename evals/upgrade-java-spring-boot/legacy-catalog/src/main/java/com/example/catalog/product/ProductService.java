package com.example.catalog.product;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository products;

    @Autowired
    public ProductService(ProductRepository products) {
        this.products = products;
    }

    @Transactional
    public Product create(CreateProductRequest request) {
        return products.save(new Product(request.getSku(), request.getName(), request.getPrice()));
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        Product product = products.findOne(id);
        if (product == null) {
            throw new ProductNotFoundException(id);
        }
        return product;
    }

    @Transactional(readOnly = true)
    public List<Product> list() {
        return products.findAll();
    }
}
