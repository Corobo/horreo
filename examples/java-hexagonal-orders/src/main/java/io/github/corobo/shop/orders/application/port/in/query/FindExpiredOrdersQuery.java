package io.github.corobo.shop.orders.application.port.in.query;

import java.util.List;
import java.util.UUID;

/**
 * Returns the ids of the pending orders whose payment window has expired, the oldest first.
 */
public interface FindExpiredOrdersQuery {

    List<UUID> find();
}
