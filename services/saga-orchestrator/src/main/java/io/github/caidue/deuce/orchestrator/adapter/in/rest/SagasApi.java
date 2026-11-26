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
import io.github.caidue.deuce.orchestrator.application.command.RunFantasyFictionSagaCommand;
import io.github.caidue.deuce.orchestrator.application.command.RunFantasyFictionSagaUseCase;
import io.github.caidue.deuce.orchestrator.application.command.StartParallelSagaCommand;
import io.github.caidue.deuce.orchestrator.application.command.StartParallelSagaUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.AsyncSagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import java.util.UUID;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

/** contracts/openapi/saga-orchestrator.yaml, used by booking-service. */
public class SagasApi implements SagasResource {

    private final RunEpicSagaUseCase runEpic;
    private final StartFairyTaleSagaUseCase startFairyTale;
    private final RunFantasyFictionSagaUseCase runFantasyFiction;
    private final StartParallelSagaUseCase startParallel;

    SagasApi(RunEpicSagaUseCase runEpic, StartFairyTaleSagaUseCase startFairyTale,
             RunFantasyFictionSagaUseCase runFantasyFiction, StartParallelSagaUseCase startParallel) {
        this.runEpic = runEpic;
        this.startFairyTale = startFairyTale;
        this.runFantasyFiction = runFantasyFiction;
        this.startParallel = startParallel;
    }

    @Override
    public SagaOutcome runEpic(DoublesSagaRequest request) {
        return outcomeOrTimeout(runEpic.handle(new RunEpicSagaCommand(sagaRequest(request, "epic"))),
                request.getBookingId());
    }

    @Override
    public SagaOutcome runFantasyFiction(DoublesSagaRequest request) {
        return outcomeOrTimeout(runFantasyFiction.handle(new RunFantasyFictionSagaCommand(
                asyncRequest(request, "fantasy-fiction"))), request.getBookingId());
    }

    @Override
    public SagaStarted startParallel(DoublesSagaRequest request) {
        startParallel.handle(new StartParallelSagaCommand(asyncRequest(request, "parallel")));
        return new SagaStarted().bookingId(request.getBookingId());
    }

    private static SagaOutcome outcomeOrTimeout(
            java.util.Optional<io.github.caidue.deuce.orchestrator.application.saga.SagaOutcome> outcome, UUID booking) {
        return outcome.map(o -> new SagaOutcome().bookingId(o.bookingId()).status(o.status()).failureReason(o.failureReason()))
                .orElseThrow(() -> new WebApplicationException(Response.status(Response.Status.GATEWAY_TIMEOUT)
                        .type("application/problem+json")
                        .entity(new Problem().type("SAGA_TIMEOUT").status(504)
                                .detail("Booking " + booking + " is still being processed"))
                        .build()));
    }

    private static AsyncSagaRequest asyncRequest(DoublesSagaRequest request, String sagaType) {
        if (request.getSlotEndsAt() == null || request.getShares() == null || request.getShares().isEmpty()) {
            throw new WebApplicationException(Response.status(Response.Status.BAD_REQUEST)
                    .type("application/problem+json")
                    .entity(new Problem().type("HOLD_REQUIRED").status(400)
                            .detail("An async saga needs the held booking's slotEndsAt and shares"))
                    .build());
        }
        return new AsyncSagaRequest(request.getBookingId(), sagaType, request.getPlayerIds(),
                request.getSlotEndsAt().toInstant(),
                request.getShares().stream().map(s -> new ShareDue(s.getPlayerId(), s.getAmountCents())).toList());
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
