package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import io.github.caidue.deuce.booking.domain.BookingRejectedException;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/**
 * Turns a hold into a booking. The Redis hold must still belong to this booking; a unique index on
 * confirmed slots is the last line of defence if two holds of the same slot ever overlap.
 * The Redis key is left to expire, because the confirmed row now blocks the slot.
 */
@ApplicationScoped
public class ConfirmBookingUseCase {

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final Clock clock;

    ConfirmBookingUseCase(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events, Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public void handle(ConfirmBookingCommand command) {
        Booking booking = bookings.find(command.booking())
                .orElseThrow(() -> new BookingNotFoundException(command.booking()));
        if (booking.status() == BookingStatus.HELD && !holds.isHeldBy(booking.slot(), booking.id())) {
            throw new BookingRejectedException(Reason.HOLD_EXPIRED, "The hold on booking %s has expired"
                    .formatted(booking.id()));
        }
        booking.confirm(clock.instant());
        bookings.update(booking);
        events.publish(booking.pullEvents());
    }
}
