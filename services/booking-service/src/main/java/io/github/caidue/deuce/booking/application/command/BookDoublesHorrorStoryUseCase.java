package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Instant;

/**
 * Horror Story saga (async, atomic, choreographed; ADR 0012), the anti-pattern: the Anthology choreography, but the
 * client waits for an all-or-nothing answer. No one coordinates the participants, so booking-service can only wait
 * for their events. When the wait runs out it fails the booking to keep its promise, and every participant has to
 * compensate, also for bookings that would have succeeded a moment later.
 */
@ApplicationScoped
public class BookDoublesHorrorStoryUseCase {

    static final String SAGA_TYPE = "horror-story";
    static final String TIMED_OUT = "TIMED_OUT";

    private final DoublesHolding holding;
    private final DoublesFailing failing;
    private final DoublesReading reading;
    private final SagaWaits waits;
    private final Clock clock;

    BookDoublesHorrorStoryUseCase(DoublesHolding holding, DoublesFailing failing, DoublesReading reading,
                                  SagaWaits waits, Clock clock) {
        this.holding = holding;
        this.failing = failing;
        this.reading = reading;
        this.waits = waits;
        this.clock = clock;
    }

    public DoublesBookingResult handle(BookDoublesHorrorStoryCommand command) {
        BookingId id = holding.holdAndCommit(BookingId.newId(), command.court(), command.startsAt(), command.players(),
                SAGA_TYPE, true).id();
        Instant deadline = clock.instant().plus(waits.horrorStory());
        while (clock.instant().isBefore(deadline)) {
            Booking booking = reading.current(id);
            if (booking.status() != BookingStatus.HELD) {
                return DoublesBookingResult.of(booking);
            }
            pause();
        }
        return DoublesBookingResult.of(failing.fail(id, TIMED_OUT));
    }

    private void pause() {
        try {
            Thread.sleep(waits.poll());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for the saga", e);
        }
    }
}
