package io.github.caidue.deuce.orchestrator.adapter.in.rest;

import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.DoublesSagaRequest;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.Problem;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.model.SagaOutcome;
import io.github.caidue.deuce.orchestrator.adapter.in.rest.contract.resources.SagasResource;
import io.github.caidue.deuce.orchestrator.application.command.RunEpicSagaCommand;
import io.github.caidue.deuce.orchestrator.application.command.RunEpicSagaUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

/** contracts/openapi/saga-orchestrator.yaml, used by booking-service. */
public class SagasApi implements SagasResource {

    private final RunEpicSagaUseCase runEpic;

    SagasApi(RunEpicSagaUseCase runEpic) {
        this.runEpic = runEpic;
    }

    @Override
    public SagaOutcome runEpic(DoublesSagaRequest request) {
        return runEpic.handle(new RunEpicSagaCommand(new SagaRequest(request.getBookingId(), request.getCourtId(),
                        request.getStartsAt().toInstant(), request.getPlayerIds())))
                .map(outcome -> new SagaOutcome().bookingId(outcome.bookingId()).status(outcome.status())
                        .failureReason(outcome.failureReason()))
                .orElseThrow(() -> new WebApplicationException(Response.status(Response.Status.GATEWAY_TIMEOUT)
                        .type("application/problem+json")
                        .entity(new Problem().type("SAGA_TIMEOUT").status(504)
                                .detail("Booking " + request.getBookingId() + " is still being processed"))
                        .build()));
    }
}
