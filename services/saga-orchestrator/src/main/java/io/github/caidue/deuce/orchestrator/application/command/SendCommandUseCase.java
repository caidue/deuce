package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.ParticipantCommands;
import jakarta.enterprise.context.ApplicationScoped;

/** Async saga step (Temporal activity): send one command to a participant over Kafka (ADR 0012). */
@ApplicationScoped
public class SendCommandUseCase {

    private final ParticipantCommands commands;

    SendCommandUseCase(ParticipantCommands commands) {
        this.commands = commands;
    }

    public void handle(SendCommandCommand command) {
        commands.send(command.command(), command.request(), command.reason());
    }
}
