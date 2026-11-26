package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.application.command.port.CourtRepository;
import io.github.caidue.deuce.booking.application.command.port.IndoorWaitlist;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.Slot;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * The indoor waitlist (ADR 0013), served by a worker every few seconds. For every start time with someone waiting:
 * while an indoor court is free then, the first booking in line moves there. Bookings that waited longer than the
 * waitlist allows are cancelled, so the players get their money and quota back.
 *
 * <p>The free court is held in Redis while the booking moves (like any new booking would), and the partial unique
 * index on confirmed slots stops two moves to one court. A booking leaves the waitlist only after its move or
 * cancellation committed; one that is no longer RAINED_OUT is simply dropped from the queue. Every round first puts
 * the RAINED_OUT bookings back into Redis, so a lost waitlist heals itself (the order is the booking time again).
 */
@ApplicationScoped
public class ServeWaitlistUseCase {

    private final BookingRepository bookings;
    private final CourtRepository courts;
    private final CourtHolds holds;
    private final IndoorWaitlist waitlist;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final WaitlistTimings timings;
    private final Clock clock;

    ServeWaitlistUseCase(BookingRepository bookings, CourtRepository courts, CourtHolds holds, IndoorWaitlist waitlist,
                         BookingEventPublisher events, SagaStepLog steps, WaitlistTimings timings,
                         Clock clock) {
        this.bookings = bookings;
        this.courts = courts;
        this.holds = holds;
        this.waitlist = waitlist;
        this.events = events;
        this.steps = steps;
        this.timings = timings;
        this.clock = clock;
    }

    @Transactional
    public void handle(ServeWaitlistCommand command) {
        List<Booking> waiting = bookings.rainedOut();
        // The database is the truth, Redis only the order: put back whatever Redis lost (ZADD NX keeps places).
        waiting.forEach(booking -> waitlist.join(booking.slot().startsAt(), booking.id(), booking.holdExpiresAt()));
        for (Instant startsAt : waitlist.startTimes()) {
            for (CourtId court : courts.indoorCourts()) {
                moveFirstInLine(startsAt, court);
            }
        }
        Instant now = clock.instant();
        Instant cutoff = now.minus(timings.maxWait());
        for (Booking booking : bookings.rainedOut()) {
            if (booking.rainedOutAt().isAfter(cutoff)) {
                continue;
            }
            booking.cancelRainedOut(now);
            bookings.update(booking);
            events.publish(booking.pullEvents());
            report(booking, Step.CANCEL_BOOKING, now);
            waitlist.leave(booking.slot().startsAt(), booking.id());
        }
    }

    private void moveFirstInLine(Instant startsAt, CourtId court) {
        Slot indoor = new Slot(court, startsAt);
        while (true) {
            Optional<BookingId> first = waitlist.first(startsAt);
            if (first.isEmpty()) {
                return;
            }
            Optional<Booking> waiting = bookings.find(first.get()).filter(b -> b.status() == BookingStatus.RAINED_OUT);
            if (waiting.isEmpty()) {
                waitlist.leave(startsAt, first.get());   // moved or cancelled before: not waiting any more
                continue;
            }
            if (bookings.isBooked(indoor) || holds.tryHold(indoor, first.get()).isEmpty()) {
                return;   // this court is taken at that time
            }
            Booking booking = waiting.get();
            Instant now = clock.instant();
            booking.moveTo(court, now);
            bookings.update(booking);
            events.publish(booking.pullEvents());
            report(booking, Step.MOVE_INDOORS, now);
            holds.release(indoor, booking.id());
            waitlist.leave(startsAt, booking.id());
            return;
        }
    }

    /** Only doubles bookings belong to a saga the lab follows. */
    private void report(Booking booking, Step step, Instant at) {
        if (booking.sagaType() != null) {
            steps.record(Report.done(booking.id().value(), step, at).sagaType(booking.sagaType()).because("RAINED_OUT"));
        }
    }
}
