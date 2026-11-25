package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;

public record HoldSlotCommand(SagaRequest request) {}
