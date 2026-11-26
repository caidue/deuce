package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.command.SendCommandCommand;
import io.github.caidue.deuce.orchestrator.application.command.SendCommandUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ParticipantCommand;
import io.quarkiverse.temporal.TemporalActivity;
import jakarta.enterprise.context.ApplicationScoped;

/** The async sagas' only activity: sending a command. Temporal retries it until Kafka accepted the command. */
@TemporalActivity
@ApplicationScoped
public class CommandActivitiesImpl implements CommandActivities {

    private final SendCommandUseCase sendCommand;

    CommandActivitiesImpl(SendCommandUseCase sendCommand) {
        this.sendCommand = sendCommand;
    }

    @Override
    public void send(ParticipantCommand command, AsyncSagaRequest request, String reason) {
        sendCommand.handle(new SendCommandCommand(command, request, reason));
    }
}
