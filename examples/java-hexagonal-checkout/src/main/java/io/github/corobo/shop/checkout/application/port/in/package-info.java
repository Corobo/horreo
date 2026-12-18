/**
 * Inbound ports: what the application offers, one interface per use case.
 *
 * <p>Split by CQRS: command ports live in the {@code command} sub-package and query ports in the
 * {@code query} sub-package. Implemented by the use cases and called by inbound adapters.
 */
package io.github.corobo.shop.checkout.application.port.in;
