package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;

public record RunEpicSagaCommand(SagaRequest request) {}
