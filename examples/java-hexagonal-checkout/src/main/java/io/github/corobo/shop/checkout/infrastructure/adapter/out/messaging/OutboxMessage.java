package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import java.util.UUID;

/**
 * One row of the outbox: an envelope waiting to be sent to its destination.
 */
record OutboxMessage(UUID id, String type, String subject, String destination, String payload) {
}
