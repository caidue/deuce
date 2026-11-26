package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import io.github.caidue.deuce.orchestrator.adapter.out.rest.booking.contract.api.DoublesBookingsApi;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.booking.contract.model.DoublesFailure;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.booking.contract.model.DoublesHold;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.booking.contract.model.DoublesHoldRequest;
import io.github.caidue.deuce.orchestrator.application.command.port.BookingParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestBookingParticipant implements BookingParticipant {

    private final DoublesBookingsApi booking;

    RestBookingParticipant(@RestClient DoublesBookingsApi booking) {
        this.booking = booking;
    }

    @Override
    public Hold hold(SagaRequest request, String sagaType) {
        try {
            DoublesHold hold = booking.holdDoubles(new DoublesHoldRequest()
                    .bookingId(request.bookingId())
                    .sagaType(sagaType)
                    .courtId(request.courtId())
                    .startsAt(request.startsAt().atOffset(ZoneOffset.UTC))
                    .playerIds(request.playerIds()));
            return Hold.held(hold.getSlotEndsAt().toInstant(), hold.getShares().stream()
                    .map(share -> new ShareDue(share.getPlayerId(), share.getAmountCents()))
                    .toList());
        } catch (WebApplicationException e) {
            if (Problems.isBusinessAnswer(e, Set.of(400, 409))) {
                return Hold.rejected(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public StepResult confirm(UUID bookingId) {
        try {
            booking.confirmDoubles(bookingId);
            return StepResult.ok();
        } catch (WebApplicationException e) {
            if (Problems.isBusinessAnswer(e, Set.of(409))) {
                return StepResult.rejected(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public void fail(UUID bookingId, String reason) {
        booking.failDoubles(bookingId, new DoublesFailure().reason(reason));
    }
}
