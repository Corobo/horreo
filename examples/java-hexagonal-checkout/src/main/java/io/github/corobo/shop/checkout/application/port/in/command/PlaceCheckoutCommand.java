package io.github.corobo.shop.checkout.application.port.in.command;

import io.github.corobo.shop.checkout.domain.CheckoutLine;
import java.util.List;
import java.util.UUID;

/**
 * Input of {@link PlaceCheckoutUseCase}.
 */
public record PlaceCheckoutCommand(UUID customerId, List<CheckoutLine> lines) {

    public PlaceCheckoutCommand {
        lines = List.copyOf(lines);
    }
}
