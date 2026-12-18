package io.github.corobo.shop.checkout.infrastructure.adapter.out.persistence;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Current-state view of a checkout, kept by {@link CheckoutProjector} from the checkout's events. The event store is
 * the source of truth.
 */
@Entity
@Table(name = "checkout")
class CheckoutEntity {

    @Id
    private UUID id;

    private UUID customerId;

    @ElementCollection
    @CollectionTable(name = "checkout_line", joinColumns = @JoinColumn(name = "checkout_id"))
    @OrderColumn(name = "position")
    private List<CheckoutLineEmbeddable> lines = new ArrayList<>();

    private String cancellationReason;

    public CheckoutEntity() {
        // for JPA
    }

    UUID getId() {
        return id;
    }

    void setId(UUID id) {
        this.id = id;
    }

    UUID getCustomerId() {
        return customerId;
    }

    void setCustomerId(UUID customerId) {
        this.customerId = customerId;
    }

    List<CheckoutLineEmbeddable> getLines() {
        return lines;
    }

    void replaceLines(List<CheckoutLineEmbeddable> newLines) {
        lines.clear();
        lines.addAll(newLines);
    }

    String getCancellationReason() {
        return cancellationReason;
    }

    void setCancellationReason(String cancellationReason) {
        this.cancellationReason = cancellationReason;
    }
}
