package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Compensation for saga step 1: the booking fails and its hold is released. Failing it again changes nothing.
 * Used by the orchestrator (REST) and by the Anthology saga (QuotaRejected, PaymentsFailed).
 */
@ApplicationScoped
public class FailDoublesBookingUseCase {

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final Clock clock;

    FailDoublesBookingUseCase(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events, Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public DoublesBookingResult handle(FailDoublesBookingCommand command) {
        Booking booking = bookings.find(command.booking())
                .orElseThrow(() -> new BookingNotFoundException(command.booking()));
        booking.fail(command.reason(), clock.instant());
        bookings.update(booking);
        events.publish(booking.pullEvents());
        holds.release(booking.slot(), booking.id());
        return DoublesBookingResult.of(booking);
    }
}
