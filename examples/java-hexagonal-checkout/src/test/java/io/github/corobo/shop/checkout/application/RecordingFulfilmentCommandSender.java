package io.github.corobo.shop.checkout.application;

import io.github.corobo.shop.checkout.application.port.out.FulfilmentCommandSender;
import io.github.corobo.shop.checkout.domain.FulfilmentCommand;
import java.util.ArrayList;
import java.util.List;

/**
 * Fake of {@link FulfilmentCommandSender} for use case tests: it keeps what was sent.
 */
public class RecordingFulfilmentCommandSender implements FulfilmentCommandSender {

    private final List<FulfilmentCommand> sent = new ArrayList<>();

    @Override
    public void send(List<FulfilmentCommand> commands) {
        sent.addAll(commands);
    }

    public List<FulfilmentCommand> sent() {
        return List.copyOf(sent);
    }
}
