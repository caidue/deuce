package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.CourtHolds;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;

/**
 * Compensation for saga step 1: the booking fails and its hold is released. Failing it again changes nothing.
 * Used by the orchestrator (REST) and by the Anthology saga (QuotaRejected, PaymentsFailed).
 */
@ApplicationScoped
public class FailDoublesBookingUseCase {

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    FailDoublesBookingUseCase(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events,
                              SagaStepLog steps, Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public DoublesBookingResult handle(FailDoublesBookingCommand command) {
        Booking booking = bookings.find(command.booking())
                .orElseThrow(() -> new BookingNotFoundException(command.booking()));
        boolean firstTime = booking.status() == BookingStatus.HELD;
        Instant now = clock.instant();
        booking.fail(command.reason(), now);
        bookings.update(booking);
        events.publish(booking.pullEvents());
        holds.release(booking.slot(), booking.id());
        if (firstTime) {
            steps.record(Report.done(booking.id().value(), Step.FAIL_BOOKING, now).sagaType(booking.sagaType())
                    .because(command.reason()));
        }
        return DoublesBookingResult.of(booking);
    }
}
