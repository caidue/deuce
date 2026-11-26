package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.IndoorWaitlist;
import io.github.caidue.deuce.booking.domain.Booking;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * RainStarted (ADR 0013): every confirmed booking on an outdoor court that starts in the rain becomes RAINED_OUT and
 * joins the indoor waitlist of its start time, earliest booking first. Returns how many bookings the rain hit.
 */
@ApplicationScoped
public class RainOutBookingsUseCase {

    private final BookingRepository bookings;
    private final IndoorWaitlist waitlist;
    private final BookingEventPublisher events;
    private final Clock clock;

    RainOutBookingsUseCase(BookingRepository bookings, IndoorWaitlist waitlist, BookingEventPublisher events,
                           Clock clock) {
        this.bookings = bookings;
        this.waitlist = waitlist;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public int handle(RainOutBookingsCommand command) {
        Instant now = clock.instant();
        List<Booking> hit = bookings.confirmedOutdoorStartingIn(command.from(), command.until());
        for (Booking booking : hit) {
            booking.rainOut(now);
            bookings.update(booking);
            events.publish(booking.pullEvents());
            // The hold expiry is set when the booking was made, so it orders the waitlist by booking time.
            waitlist.join(booking.slot().startsAt(), booking.id(), booking.holdExpiresAt());
        }
        return hit.size();
    }
}
