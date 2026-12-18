package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.CancelCheckoutUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutCommand;
import io.github.corobo.shop.checkout.application.port.in.command.PlaceCheckoutUseCase;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.domain.CheckoutLine;
import io.github.corobo.shop.checkout.domain.Money;
import io.github.corobo.shop.checkout.infrastructure.adapter.in.rest.api.CheckoutsApi;
import io.github.corobo.shop.checkout.infrastructure.adapter.in.rest.model.CancelCheckoutRequest;
import io.github.corobo.shop.checkout.infrastructure.adapter.in.rest.model.CheckoutLineRequest;
import io.github.corobo.shop.checkout.infrastructure.adapter.in.rest.model.CheckoutResponse;
import io.github.corobo.shop.checkout.infrastructure.adapter.in.rest.model.PlaceCheckoutRequest;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP adapter for checkouts: maps requests to the inbound ports and their results to responses.
 */
@RestController
class CheckoutController implements CheckoutsApi {

    private final PlaceCheckoutUseCase placeCheckout;
    private final CancelCheckoutUseCase cancelCheckout;

    CheckoutController(PlaceCheckoutUseCase placeCheckout, CancelCheckoutUseCase cancelCheckout) {
        this.placeCheckout = placeCheckout;
        this.cancelCheckout = cancelCheckout;
    }

    @Override
    public ResponseEntity<CheckoutResponse> placeCheckout(PlaceCheckoutRequest placeCheckoutRequest) {
        var id = placeCheckout.place(toCommand(placeCheckoutRequest));
        return ResponseEntity.created(URI.create("/checkouts/" + id.value())).body(new CheckoutResponse(id.value()));
    }

    @Override
    public ResponseEntity<Void> cancelCheckout(UUID id, CancelCheckoutRequest cancelCheckoutRequest) {
        cancelCheckout.cancel(new CancelCheckoutCommand(new CheckoutId(id), cancelCheckoutRequest.reason()));
        return ResponseEntity.noContent().build();
    }

    private static PlaceCheckoutCommand toCommand(PlaceCheckoutRequest request) {
        return new PlaceCheckoutCommand(request.customerId(),
                request.lines().stream().map(CheckoutController::toLine).toList());
    }

    private static CheckoutLine toLine(CheckoutLineRequest line) {
        return new CheckoutLine(line.productId(), line.quantity(), new Money(line.unitPriceMinor(), line.currency()));
    }
}
