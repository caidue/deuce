package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.application.command.port.CourtRepository;
import io.github.caidue.deuce.booking.application.command.port.RainForecast;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingRejectedException;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import io.github.caidue.deuce.booking.domain.Court;
import io.github.caidue.deuce.booking.domain.Slot;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Holds a slot for a player: Redis keeps others away until the hold expires, and the booking is stored
 * as HELD together with a BookingHeld event in one transaction.
 */
@ApplicationScoped
public class HoldCourtUseCase {

    private final CourtRepository courts;
    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final RainForecast forecast;
    private final Clock clock;

    HoldCourtUseCase(
            CourtRepository courts,
            BookingRepository bookings,
            CourtHolds holds,
            BookingEventPublisher events,
            RainForecast forecast,
            Clock clock) {
        this.forecast = forecast;
        this.courts = courts;
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public HeldCourt handle(HoldCourtCommand command) {
        if (command.bookingId().isPresent()) {
            var earlier = bookings.find(command.bookingId().get());
            if (earlier.isPresent()) {
                return repeated(earlier.get(), command);
            }
        }
        Court court = courts.find(command.court()).orElseThrow(() -> new BookingRejectedException(
                Reason.UNKNOWN_COURT, "No court " + command.court().value()));
        Slot slot = new Slot(court.id(), command.startsAt());
        court.requireOpen(slot);
        court.requirePlayable(slot, forecast.rainsAt(slot.startsAt()));
        if (bookings.isBooked(slot)) {
            throw new BookingRejectedException(Reason.SLOT_BOOKED, "The slot is already booked");
        }

        BookingId id = command.bookingId().orElseGet(BookingId::newId);
        Instant expiresAt = holds.tryHold(slot, id).orElseThrow(() -> new BookingRejectedException(
                Reason.SLOT_HELD, "Another player holds the slot"));
        try {
            Booking booking = Booking.hold(id, slot, command.player(), expiresAt, clock.instant());
            bookings.add(booking);
            events.publish(booking.pullEvents());
            return new HeldCourt(id, expiresAt);
        } catch (RuntimeException e) {
            // The transaction rolls back, so nobody owns the hold: give the slot back right away.
            holds.release(slot, id);
            throw e;
        }
    }

    /**
     * The client repeats a hold it made before (it chose the id, ADR 0020): the same answer again, whatever became of
     * the booking since. An id used for another slot or player is a client error.
     */
    private static HeldCourt repeated(Booking earlier, HoldCourtCommand command) {
        boolean same = earlier.kind() == Booking.Kind.SINGLE
                && earlier.slot().court().equals(command.court())
                && earlier.slot().startsAt().equals(command.startsAt())
                && earlier.players().equals(List.of(command.player()));
        if (!same) {
            throw new BookingRejectedException(Reason.INVALID_STATE,
                    "Booking %s holds another slot or player".formatted(earlier.id().value()));
        }
        return new HeldCourt(earlier.id(), earlier.holdExpiresAt(), true);
    }
}
