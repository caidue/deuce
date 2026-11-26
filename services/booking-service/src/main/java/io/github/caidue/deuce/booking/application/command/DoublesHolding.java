package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.application.command.port.CourtRepository;
import io.github.caidue.deuce.booking.application.command.port.RainForecast;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import io.github.caidue.deuce.booking.domain.BookingRejectedException;
import io.github.caidue.deuce.booking.domain.Court;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import io.github.caidue.deuce.booking.domain.Slot;
import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Saga step 1, the same for every saga variant: hold the slot in Redis and store the doubles booking as HELD.
 * Shared by the use cases that start or take part in a saga (not a use case itself). Runs in the caller's
 * transaction.
 */
@ApplicationScoped
public class DoublesHolding {

    private final CourtRepository courts;
    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final RainForecast forecast;
    private final Clock clock;

    DoublesHolding(CourtRepository courts, BookingRepository bookings, CourtHolds holds, BookingEventPublisher events,
                   SagaStepLog steps, RainForecast forecast, Clock clock) {
        this.forecast = forecast;
        this.courts = courts;
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    /**
     * Holds in its own transaction, committed when this returns, so other services (the orchestrator, the
     * choreography participants) see the booking while the caller goes on. With {@code requestParticipants} it also
     * announces DoublesBookingRequested, like the Anthology saga.
     */
    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Booking holdAndCommit(BookingId id, CourtId courtId, Instant startsAt, List<PlayerId> players,
                                 String sagaType, boolean requestParticipants) {
        Booking booking = hold(id, courtId, startsAt, players, sagaType);
        if (requestParticipants) {
            booking.requestParticipants(clock.instant());
        }
        events.publish(booking.pullEvents());
        steps.record(heldStep(booking));
        return booking;
    }

    /** Telemetry for step 1 (ADR 0011). */
    public Report heldStep(Booking booking) {
        return Report.done(booking.id().value(), Step.HOLD_SLOT, clock.instant()).sagaType(booking.sagaType());
    }

    public Booking hold(BookingId id, CourtId courtId, Instant startsAt, List<PlayerId> players, String sagaType) {
        Court court = courts.find(courtId).orElseThrow(() -> new BookingRejectedException(
                Reason.UNKNOWN_COURT, "No court " + courtId.value()));
        Slot slot = new Slot(court.id(), startsAt);
        court.requireOpen(slot);
        court.requirePlayable(slot, forecast.rainsAt(slot.startsAt()));
        if (bookings.isBooked(slot)) {
            throw new BookingRejectedException(Reason.SLOT_BOOKED, "The slot is already booked");
        }
        Instant expiresAt = holds.tryHold(slot, id).orElseThrow(() -> new BookingRejectedException(
                Reason.SLOT_HELD, "Another booking holds the slot"));
        try {
            Booking booking = Booking.holdDoubles(id, slot, players, court.priceCents(), sagaType, expiresAt,
                    clock.instant());
            bookings.add(booking);
            return booking;
        } catch (RuntimeException e) {
            holds.release(slot, id);
            throw e;
        }
    }
}
