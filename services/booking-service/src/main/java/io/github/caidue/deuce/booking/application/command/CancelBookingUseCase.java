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
 * Cancels a held or confirmed booking and frees the slot. The Redis hold is released in both cases:
 * a confirmed booking may still own its key until the TTL runs out.
 */
@ApplicationScoped
public class CancelBookingUseCase {

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final Clock clock;

    CancelBookingUseCase(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events, Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void handle(CancelBookingCommand command) {
        Booking booking = bookings.find(command.booking())
                .orElseThrow(() -> new BookingNotFoundException(command.booking()));
        booking.cancel(clock.instant());
        bookings.update(booking);
        events.publish(booking.pullEvents());
        holds.release(booking.slot(), booking.id());
    }
}
