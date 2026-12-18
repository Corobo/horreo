package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import io.github.corobo.shop.checkout.application.port.out.FulfilmentCommandSender;
import io.github.corobo.shop.checkout.domain.ChargePayment;
import io.github.corobo.shop.checkout.domain.FulfilmentCommand;
import io.github.corobo.shop.checkout.domain.ReleaseStock;
import io.github.corobo.shop.checkout.domain.ReserveStock;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends the commands of a fulfilment to the services that own them, through the outbox in the caller's transaction.
 * The type of each command is named by its owner. Subject and payload carry the checkout id, which every reply carries
 * back in its payload.
 */
@Component
class FulfilmentCommandsOutboxAdapter implements FulfilmentCommandSender {

    private static final String SOURCE = "/checkout-service";

    private final Outbox outbox;
    private final JsonMapper json;
    private final Clock clock;

    FulfilmentCommandsOutboxAdapter(Outbox outbox, JsonMapper json, Clock clock) {
        this.outbox = outbox;
        this.json = json;
        this.clock = clock;
    }

    @Override
    public void send(List<FulfilmentCommand> commands) {
        for (var command : commands) {
            switch (command) {
                case ReserveStock reserve -> outbox.append(Destinations.STOCK_COMMANDS,
                        envelope("io.github.corobo.shop.inventory.reserve-stock.v1", command, ReserveStockV1.from(reserve)));
                case ChargePayment charge -> outbox.append(Destinations.PAYMENT_COMMANDS,
                        envelope("io.github.corobo.shop.payments.charge-payment.v1", command, ChargePaymentV1.from(charge)));
                case ReleaseStock release -> outbox.append(Destinations.STOCK_COMMANDS,
                        envelope("io.github.corobo.shop.inventory.release-stock.v1", command, ReleaseStockV1.from(release)));
            }
        }
    }

    private EventEnvelope envelope(String type, FulfilmentCommand command, Object payload) {
        return EventEnvelope.of(SOURCE, type, command.checkoutId().value().toString(), clock.instant(),
                json.valueToTree(payload));
    }
}
