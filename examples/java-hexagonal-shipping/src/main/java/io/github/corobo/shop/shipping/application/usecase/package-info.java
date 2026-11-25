/**
 * Use cases: implementations of the inbound ports that orchestrate the domain.
 *
 * <p>Command handlers are in the {@code command} sub-package and query handlers in {@code query}. They depend
 * only on the domain, the ports and the JDK. They are plain classes; wiring and transactions are applied from
 * the configuration package.
 */
package io.github.corobo.shop.shipping.application.usecase;
