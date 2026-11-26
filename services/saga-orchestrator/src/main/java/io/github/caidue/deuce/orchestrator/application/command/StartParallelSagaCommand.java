package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;

public record StartParallelSagaCommand(AsyncSagaRequest request) {}
