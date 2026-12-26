package io.github.corobo.shop.inventory.features.reservestock;

import io.github.corobo.shop.inventory.shared.messaging.Destinations;
import io.github.corobo.shop.inventory.shared.messaging.EventReader;
import io.github.corobo.shop.inventory.shared.messaging.Inbox;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Reserves stock for every order placed, each event id once.
 */
@Component
class ReserveStockListener {

    static final String CONSUMER = "reserve-stock";
    static final String ORDER_PLACED = "io.github.corobo.shop.orders.order-placed.v1";

    private static final Logger log = LoggerFactory.getLogger(ReserveStockListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final ReserveStockHandler handler;

    ReserveStockListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            ReserveStockHandler handler) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.handler = handler;
    }

    @KafkaListener(topics = Destinations.ORDER_EVENTS, groupId = "${spring.application.name}." + CONSUMER)
    void on(String body) {
        handle(body);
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
                    handler.reserve(placed.orderId(), placed.lines().stream()
                            .collect(Collectors.toMap(OrderPlacedV1.Line::sku, OrderPlacedV1.Line::quantity)));
                }
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }
}
