package io.github.caidue.deuce.orchestrator.adapter.in.rest;

import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.DoublesSagaRequest;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.Problem;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.SagaOutcome;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.SagaStarted;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.resources.SagasResource;
import io.github.caidue.deuce.orchestrator.application.command.RunEpicSagaCommand;
import io.github.caidue.deuce.orchestrator.application.command.RunEpicSagaUseCase;
import io.github.caidue.deuce.orchestrator.application.command.StartFairyTaleSagaCommand;
import io.github.caidue.deuce.orchestrator.application.command.StartFairyTaleSagaUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

/** contracts/openapi/saga-orchestrator.yaml, used by booking-service. */
public class SagasApi implements SagasResource {

    private final RunEpicSagaUseCase runEpic;
    private final StartFairyTaleSagaUseCase startFairyTale;

    SagasApi(RunEpicSagaUseCase runEpic, StartFairyTaleSagaUseCase startFairyTale) {
        this.runEpic = runEpic;
        this.startFairyTale = startFairyTale;
    }

    @Override
    public SagaOutcome runEpic(DoublesSagaRequest request) {
        return runEpic.handle(new RunEpicSagaCommand(sagaRequest(request, "epic")))
                .map(outcome -> new SagaOutcome().bookingId(outcome.bookingId()).status(outcome.status())
                        .failureReason(outcome.failureReason()))
                .orElseThrow(() -> new WebApplicationException(Response.status(Response.Status.GATEWAY_TIMEOUT)
                        .type("application/problem+json")
                        .entity(new Problem().type("SAGA_TIMEOUT").status(504)
                                .detail("Booking " + request.getBookingId() + " is still being processed"))
                        .build()));
    }

    @Override
    public SagaStarted startFairyTale(DoublesSagaRequest request) {
        startFairyTale.handle(new StartFairyTaleSagaCommand(sagaRequest(request, "fairy-tale")));
        return new SagaStarted().bookingId(request.getBookingId());
    }

    private static SagaRequest sagaRequest(DoublesSagaRequest request, String sagaType) {
        return new SagaRequest(request.getBookingId(), sagaType, request.getCourtId(), request.getStartsAt().toInstant(),
                request.getPlayerIds());
    }
}
