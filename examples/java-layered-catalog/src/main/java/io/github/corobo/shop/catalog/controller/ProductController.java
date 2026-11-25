package io.github.corobo.shop.catalog.controller;

import io.github.corobo.shop.catalog.controller.api.ProductsApi;
import io.github.corobo.shop.catalog.dto.ChangePriceRequest;
import io.github.corobo.shop.catalog.dto.CreateProductRequest;
import io.github.corobo.shop.catalog.dto.ProductResponse;
import io.github.corobo.shop.catalog.model.Product;
import io.github.corobo.shop.catalog.service.ProductService;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for products, implementing the interface generated from the OpenAPI contract.
 */
@RestController
class ProductController implements ProductsApi {

    private final ProductService products;

    ProductController(ProductService products) {
        this.products = products;
    }

    @Override
    public ResponseEntity<ProductResponse> createProduct(CreateProductRequest request) {
        var product = products.create(request.name(), request.priceCents());
        return ResponseEntity.created(URI.create("/products/" + product.getId())).body(toResponse(product));
    }

    @Override
    public ResponseEntity<ProductResponse> getProduct(UUID id) {
        return ResponseEntity.ok(toResponse(products.get(id)));
    }

    @Override
    public ResponseEntity<ProductResponse> changePrice(UUID id, ChangePriceRequest request) {
        return ResponseEntity.ok(toResponse(products.changePrice(id, request.priceCents())));
    }

    private static ProductResponse toResponse(Product product) {
        return new ProductResponse(product.getId(), product.getName(), product.getPriceCents());
    }
}
