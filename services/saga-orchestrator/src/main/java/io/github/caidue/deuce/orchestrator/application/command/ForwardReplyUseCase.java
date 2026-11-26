package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.SagaSignals;
import jakarta.enterprise.context.ApplicationScoped;

/** A participant answered an async saga's command: hand the answer to the waiting saga (ADR 0012). */
@ApplicationScoped
public class ForwardReplyUseCase {

    private final SagaSignals signals;

    ForwardReplyUseCase(SagaSignals signals) {
        this.signals = signals;
    }

    public void handle(ForwardReplyCommand command) {
        signals.reply(command.sagaType(), command.bookingId(), command.reply());
    }
}
