package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;

/** Sends commands to the participants' command topics (contracts/commands). Returns once Kafka has them. */
public interface ParticipantCommands {

    void send(ParticipantCommand command, AsyncSagaRequest request, String reason);
}
