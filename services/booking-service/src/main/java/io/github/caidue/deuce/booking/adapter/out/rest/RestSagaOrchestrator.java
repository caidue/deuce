package io.github.caidue.deuce.booking.adapter.out.rest;

import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.api.SagasApi;
import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.model.DoublesSagaRequest;
import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.model.SagaOutcome;
import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.PlayerId;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.time.ZoneOffset;
import java.util.Optional;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** Calls saga-orchestrator with the client generated from contracts/openapi/saga-orchestrator.yaml. */
@ApplicationScoped
class RestSagaOrchestrator implements SagaOrchestrator {

    private final SagasApi sagas;

    RestSagaOrchestrator(@RestClient SagasApi sagas) {
        this.sagas = sagas;
    }

    @Override
    public Outcome run(Request request) {
        try {
            SagaOutcome outcome = sagas.runEpic(contract(request));
            return new Outcome(outcome.getStatus(), Optional.ofNullable(outcome.getFailureReason()));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 504) {
                return new Outcome("PENDING", Optional.empty());
            }
            throw e;
        }
    }

    @Override
    public void start(Request request) {
        sagas.startFairyTale(contract(request));
    }

    private static DoublesSagaRequest contract(Request request) {
        return new DoublesSagaRequest()
                .bookingId(request.bookingId().value())
                .courtId(request.court().value())
                .startsAt(request.startsAt().atOffset(ZoneOffset.UTC))
                .playerIds(request.players().stream().map(PlayerId::value).toList());
    }
}
