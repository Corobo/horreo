package io.github.corobo.shop.checkout.application.port.out;

import io.github.corobo.shop.checkout.domain.FulfilmentCommand;
import java.util.List;

/**
 * Hands the commands of a fulfilment over for sending to other services, in the same transaction as its new state.
 */
public interface FulfilmentCommandSender {

    void send(List<FulfilmentCommand> commands);
}
