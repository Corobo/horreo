package io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging;

import io.github.corobo.shop.checkout.application.port.in.command.HandlePaymentReplyUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.HandleStockReplyUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.PaymentReplyCommand;
import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentCommand;
import io.github.corobo.shop.checkout.application.port.in.command.StartCheckoutFulfilmentUseCase;
import io.github.corobo.shop.checkout.application.port.in.command.StockReplyCommand;
import io.github.corobo.shop.checkout.domain.CheckoutId;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Drives the fulfilment of checkouts: starts it when a checkout is placed and moves it on with each reply of the
 * inventory and payment services, each message once. Every one of them carries the checkout id in its payload.
 */
@Component
class CheckoutFulfilmentListener {

    static final String CONSUMER = "checkout-fulfilment";
    static final String CHECKOUT_PLACED = "io.github.corobo.shop.checkout.checkout-placed.v1";
    static final String STOCK_RESERVED = "io.github.corobo.shop.inventory.stock-reserved.v1";
    static final String STOCK_UNAVAILABLE = "io.github.corobo.shop.inventory.stock-unavailable.v1";
    static final String PAYMENT_CHARGED = "io.github.corobo.shop.payments.payment-charged.v1";
    static final String PAYMENT_DECLINED = "io.github.corobo.shop.payments.payment-declined.v1";

    private static final Logger log = LoggerFactory.getLogger(CheckoutFulfilmentListener.class);

    private final EventReader reader;
    private final Inbox inbox;
    private final TransactionTemplate transaction;
    private final StartCheckoutFulfilmentUseCase start;
    private final HandleStockReplyUseCase stockReply;
    private final HandlePaymentReplyUseCase paymentReply;

    CheckoutFulfilmentListener(EventReader reader, Inbox inbox, TransactionTemplate transaction,
            StartCheckoutFulfilmentUseCase start, HandleStockReplyUseCase stockReply,
            HandlePaymentReplyUseCase paymentReply) {
        this.reader = reader;
        this.inbox = inbox;
        this.transaction = transaction;
        this.start = start;
        this.stockReply = stockReply;
        this.paymentReply = paymentReply;
    }

    @KafkaListener(topics = {Destinations.CHECKOUT_EVENTS, Destinations.STOCK_EVENTS, Destinations.PAYMENT_EVENTS},
            groupId = "${spring.application.name}.checkout-fulfilment")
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
                case CHECKOUT_PLACED -> start.start(new StartCheckoutFulfilmentCommand(checkoutId(envelope)));
                case STOCK_RESERVED -> stockReply.handle(new StockReplyCommand(checkoutId(envelope), true));
                case STOCK_UNAVAILABLE -> stockReply.handle(new StockReplyCommand(checkoutId(envelope), false));
                case PAYMENT_CHARGED -> paymentReply.handle(new PaymentReplyCommand(checkoutId(envelope), true));
                case PAYMENT_DECLINED -> paymentReply.handle(new PaymentReplyCommand(checkoutId(envelope), false));
                default -> log.debug("Ignoring event type {}", envelope.type());
            }
        });
    }

    private CheckoutId checkoutId(EventEnvelope envelope) {
        var reference = reader.payload(envelope, CheckoutReferenceV1.class);
        if (reference.checkoutId() == null) {
            throw new InvalidEventException("No checkout id in " + envelope.type(), null);
        }
        return new CheckoutId(reference.checkoutId());
    }
}
