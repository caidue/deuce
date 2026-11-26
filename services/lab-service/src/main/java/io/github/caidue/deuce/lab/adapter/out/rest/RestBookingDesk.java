package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.api.CourtsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.api.PublicDoublesBookingsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.model.CourtAvailability;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.model.DoublesBooking;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.model.DoublesBookingRequest;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.model.DoublesBookingStarted;
import io.github.caidue.deuce.lab.adapter.out.rest.booking.contract.model.Problem;
import io.github.caidue.deuce.lab.application.command.port.BookingDesk;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/**
 * booking-service's public doubles API. The generated client returns raw responses (return-response=true),
 * because the answer to POST /doubles-bookings depends on the saga variant: 201, 202, 409 or 504 all mean a saga
 * started; a problem+json body means it did not. A system test found that the client throws anyway, see answer.
 */
@ApplicationScoped
class RestBookingDesk implements BookingDesk {

    private final PublicDoublesBookingsApi doubles;
    private final CourtsApi courts;

    RestBookingDesk(@RestClient PublicDoublesBookingsApi doubles, @RestClient CourtsApi courts) {
        this.doubles = doubles;
        this.courts = courts;
    }

    @Override
    public Attempt book(String sagaType, String courtId, Instant startsAt, List<String> playerIds) {
        try (Response response = answer(() -> doubles.bookDoubles(sagaType, new DoublesBookingRequest()
                .courtId(courtId).startsAt(startsAt.atOffset(ZoneOffset.UTC)).playerIds(playerIds)))) {
            MediaType type = response.getMediaType();
            if (type != null && type.getSubtype().contains("problem")) {
                Problem problem = response.readEntity(Problem.class);
                return Attempt.rejected(problem.getType() + ": " + problem.getDetail());
            }
            if (response.getStatus() >= 500 && response.getStatus() != 504) {
                throw new IllegalStateException("booking-service answered " + response.getStatus());
            }
            return Attempt.started(response.readEntity(DoublesBookingStarted.class).getBookingId());
        }
    }

    @Override
    public Optional<Booking> booking(UUID bookingId) {
        try (Response response = answer(() -> doubles.getDoublesBooking(bookingId))) {
            if (response.getStatus() == 404) {
                return Optional.empty();
            }
            DoublesBooking booking = response.readEntity(DoublesBooking.class);
            return Optional.of(new Booking(booking.getId(), booking.getStatus(), booking.getFailureReason(),
                    booking.getCourtId(), booking.getStartsAt().toInstant()));
        }
    }

    /**
     * The client still throws for 4xx and 5xx although it returns raw responses; for these calls every status is
     * an answer to look at.
     */
    private static Response answer(Supplier<Response> call) {
        try {
            return call.get();
        } catch (WebApplicationException e) {
            return e.getResponse();
        }
    }

    @Override
    public String slotStatus(String courtId, LocalDate clubDate, Instant startsAt) {
        try (Response response = courts.getCourtAvailability(courtId, clubDate)) {
            return response.readEntity(CourtAvailability.class).getSlots().stream()
                    .filter(slot -> slot.getStartsAt().toInstant().equals(startsAt))
                    .map(slot -> slot.getStatus().toString())
                    .findFirst().orElse("UNKNOWN");
        }
    }
}
