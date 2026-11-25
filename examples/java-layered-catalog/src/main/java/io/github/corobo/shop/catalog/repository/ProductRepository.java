package io.github.corobo.shop.catalog.repository;

import io.github.corobo.shop.catalog.model.Product;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, UUID> {
}
