package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.temporal.activity.ActivityInterface;

@ActivityInterface
public interface CommandActivities {

    void send(ParticipantCommand command, AsyncSagaRequest request, String reason);
}
