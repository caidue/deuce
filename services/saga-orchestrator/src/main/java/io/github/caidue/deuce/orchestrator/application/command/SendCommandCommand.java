package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;

public record SendCommandCommand(ParticipantCommand command, AsyncSagaRequest request, String reason) {}
