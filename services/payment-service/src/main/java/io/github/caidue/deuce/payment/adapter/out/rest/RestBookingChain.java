package io.github.caidue.deuce.payment.adapter.out.rest;

import io.github.caidue.deuce.payment.adapter.out.rest.booking.contract.api.DoublesBookingsApi;
import io.github.caidue.deuce.payment.adapter.out.rest.booking.contract.model.Problem;
import io.github.caidue.deuce.payment.application.command.port.BookingChain;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/**
 * booking-service's participant confirmation (contracts/openapi/booking-service.yaml). 409 is a business answer:
 * the hold ran out (HOLD_EXPIRED) or the booking already failed (INVALID_STATE).
 */
@ApplicationScoped
class RestBookingChain implements BookingChain {

    private final DoublesBookingsApi bookings;

    RestBookingChain(@RestClient DoublesBookingsApi bookings) {
        this.bookings = bookings;
    }

    @Override
    public Optional<String> confirm(UUID bookingId) {
        try {
            bookings.confirmDoubles(bookingId);
            return Optional.empty();
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 409) {
                return Optional.of(e.getResponse().readEntity(Problem.class).getType());
            }
            throw e;
        }
    }
}
