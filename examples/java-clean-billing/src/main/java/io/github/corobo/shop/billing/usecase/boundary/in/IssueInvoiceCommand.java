package io.github.corobo.shop.billing.usecase.boundary.in;

import io.github.corobo.shop.billing.entity.Money;
import java.util.UUID;

/**
 * Input of {@link IssueInvoiceUseCase}.
 */
public record IssueInvoiceCommand(UUID customerId, Money amount) {
}
