package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;

/**
 * Compensation for saga step 1, shared by the use cases that fail a doubles booking (not a use case itself): the
 * booking fails, DoublesBookingFailed tells the participants, and the hold is released. Failing again changes
 * nothing. Joins the caller's transaction, or starts one.
 */
@ApplicationScoped
public class DoublesFailing {

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    DoublesFailing(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events, SagaStepLog steps,
                   Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public Booking fail(BookingId id, String reason) {
        Booking booking = bookings.find(id).orElseThrow(() -> new BookingNotFoundException(id));
        boolean firstTime = booking.status() == BookingStatus.HELD;
        Instant now = clock.instant();
        booking.fail(reason, now);
        bookings.update(booking);
        events.publish(booking.pullEvents());
        holds.release(booking.slot(), booking.id());
        if (firstTime) {
            steps.record(Report.done(booking.id().value(), Step.FAIL_BOOKING, now).sagaType(booking.sagaType())
                    .because(reason));
        }
        return booking;
    }
}
