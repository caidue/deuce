package io.github.caidue.deuce.coaching.adapter.out.rest;

import io.github.caidue.deuce.coaching.adapter.out.rest.booking.contract.api.PublicBookingsApi;
import io.github.caidue.deuce.coaching.adapter.out.rest.booking.contract.model.HoldCourtRequest;
import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/**
 * booking-service's singles API (contracts/openapi/booking-service.yaml). Its confirmation and cancellation answer
 * INVALID_STATE when repeated; a retried step reads the booking back and counts its own earlier success as done.
 */
@ApplicationScoped
class RestCourtDesk implements CourtDesk {

    private final PublicBookingsApi bookings;

    RestCourtDesk(@RestClient PublicBookingsApi bookings) {
        this.bookings = bookings;
    }

    @Override
    public CourtHold hold(UUID bookingId, String courtId, Instant startsAt, String playerId) {
        try {
            return CourtHold.held(bookings.holdCourt(new HoldCourtRequest().bookingId(bookingId).courtId(courtId)
                    .startsAt(startsAt.atOffset(ZoneOffset.UTC)).playerId(playerId)).getBookingId());
        } catch (WebApplicationException e) {
            if (Problems.isAnswer(e)) {
                return CourtHold.rejected(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public StepResult confirm(UUID bookingId) {
        try (var ignored = bookings.confirmBooking(bookingId)) {
            return StepResult.ok();
        } catch (WebApplicationException e) {
            if (!Problems.isAnswer(e)) {
                throw e;
            }
            String type = Problems.type(e);
            if ("INVALID_STATE".equals(type) && "CONFIRMED".equals(bookings.getBooking(bookingId).getStatus())) {
                return StepResult.ok();
            }
            return StepResult.no(type);
        }
    }

    @Override
    public void cancel(UUID bookingId) {
        try (var ignored = bookings.cancelBooking(bookingId)) {
            // cancelled
        } catch (WebApplicationException e) {
            if (!(Problems.isAnswer(e) && "INVALID_STATE".equals(Problems.type(e))
                    && "CANCELLED".equals(bookings.getBooking(bookingId).getStatus()))) {
                throw e;
            }
        }
    }
}
