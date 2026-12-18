package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

/**
 * Sends one outbox message to the broker and returns only once the broker has acknowledged it.
 */
interface MessageSender {

    void send(OutboxMessage message) throws Exception;
}
