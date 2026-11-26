package io.github.caidue.deuce.booking.adapter.out.rest;

import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.api.SagasApi;
import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.model.DoublesSagaRequest;
import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.model.SagaOutcome;
import io.github.caidue.deuce.booking.adapter.out.rest.orchestrator.contract.model.SagaShare;
import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.github.caidue.deuce.booking.domain.Booking;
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

    @Override
    public Outcome runAsync(Booking heldBooking) {
        try {
            SagaOutcome outcome = sagas.runFantasyFiction(asyncContract(heldBooking));
            return new Outcome(outcome.getStatus(), Optional.ofNullable(outcome.getFailureReason()));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 504) {
                return new Outcome("PENDING", Optional.empty());
            }
            throw e;
        }
    }

    @Override
    public void startAsync(Booking heldBooking) {
        sagas.startParallel(asyncContract(heldBooking));
    }

    /** The async sagas start from booking-service's hold, so they get its slot end and shares. */
    private static DoublesSagaRequest asyncContract(Booking booking) {
        return new DoublesSagaRequest()
                .bookingId(booking.id().value())
                .courtId(booking.slot().court().value())
                .startsAt(booking.slot().startsAt().atOffset(ZoneOffset.UTC))
                .playerIds(booking.players().stream().map(PlayerId::value).toList())
                .slotEndsAt(booking.slot().endsAt().atOffset(ZoneOffset.UTC))
                .shares(booking.shares().stream()
                        .map(s -> new SagaShare().playerId(s.player().value()).amountCents(s.amountCents())).toList());
    }

    private static DoublesSagaRequest contract(Request request) {
        return new DoublesSagaRequest()
                .bookingId(request.bookingId().value())
                .courtId(request.court().value())
                .startsAt(request.startsAt().atOffset(ZoneOffset.UTC))
                .playerIds(request.players().stream().map(PlayerId::value).toList());
    }
}
