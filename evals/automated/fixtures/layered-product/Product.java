package com.acme.catalog.model;

import java.util.Objects;
import java.util.UUID;

/**
 * A product that can be sold. Its name and price are always valid.
 */
public class Product {

    private final UUID id;

    private String name;

    private long priceCents;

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
        if (newPriceCents <= 0) {
            throw new IllegalArgumentException("A price is positive");
        }
        this.priceCents = newPriceCents;
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public long priceCents() {
        return priceCents;
    }
}
