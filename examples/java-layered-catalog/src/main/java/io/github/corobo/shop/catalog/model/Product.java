package io.github.corobo.shop.catalog.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * A product that can be sold. Its name and price are always valid.
 */
@Entity
@Table(name = "product")
public class Product {

    @Id
    private UUID id;

    private String name;

    private long priceCents;

    protected Product() {
        // for JPA
    }

    public Product(UUID id, String name, long priceCents) {
        this.id = Objects.requireNonNull(id, "id");
        rename(name);
        changePrice(priceCents);
    }

    public void rename(String newName) {
        if (newName == null || newName.isBlank() || newName.length() > 120) {
            throw new IllegalArgumentException("A product name has 1 to 120 characters");
        }
        this.name = newName.strip();
    }

    public void changePrice(long newPriceCents) {
        if (newPriceCents < 0) {
            throw new IllegalArgumentException("A price cannot be negative");
        }
        this.priceCents = newPriceCents;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public long getPriceCents() {
        return priceCents;
    }
}
