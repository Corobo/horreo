package io.github.corobo.shop.shipping.application.port.in.command;

/**
 * Starts preparing the shipment of a placed order. Preparing it again has no effect.
 */
public interface PrepareShipmentUseCase {

    void prepare(PrepareShipmentCommand command);
}
