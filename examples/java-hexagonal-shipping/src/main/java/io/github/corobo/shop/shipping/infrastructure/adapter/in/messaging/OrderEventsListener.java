package io.github.corobo.shop.shipping.infrastructure.adapter.in.messaging;

import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentCommand;
import io.github.corobo.shop.shipping.application.port.in.command.PrepareShipmentUseCase;
import io.github.corobo.shop.shipping.domain.OrderId;
import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.Destinations;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Handles the order events this service reacts to, each exactly once.
 */
@Component
class OrderEventsListener {

    static final String CONSUMER = "order-events-listener";
    static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";

    private static final Logger log = LoggerFactory.getLogger(OrderEventsListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final PrepareShipmentUseCase prepareShipment;

    OrderEventsListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            PrepareShipmentUseCase prepareShipment) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.prepareShipment = prepareShipment;
    }

    @RabbitListener(queues = Destinations.ORDER_EVENTS_QUEUE)
    void on(Message message) {
        handle(new String(message.getBody(), StandardCharsets.UTF_8));
    }

    void handle(String body) {
        var envelope = reader.envelope(body);
        transaction.executeWithoutResult(status -> {
            if (!inbox.firstDelivery(CONSUMER, envelope)) {
                log.debug("Skipping duplicate event {}", envelope.id());
                return;
            }
            switch (envelope.type()) {
                case ORDER_PLACED -> {
                    var placed = reader.payload(envelope, OrderPlacedV1.class);
                    prepareShipment.prepare(new PrepareShipmentCommand(new OrderId(placed.orderId())));
                }
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
}
