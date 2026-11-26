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
        Court court = courts.find(command.court()).orElseThrow(() -> new BookingRejectedException(
                Reason.UNKNOWN_COURT, "No court " + command.court().value()));
        Slot slot = new Slot(court.id(), command.startsAt());
        court.requireOpen(slot);
        court.requirePlayable(slot, forecast.rainsAt(slot.startsAt()));
        if (bookings.isBooked(slot)) {
            throw new BookingRejectedException(Reason.SLOT_BOOKED, "The slot is already booked");
        }

        BookingId id = BookingId.newId();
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
}
