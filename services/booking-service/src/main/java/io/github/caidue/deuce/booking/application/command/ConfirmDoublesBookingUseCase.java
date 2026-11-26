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
 * Saga step 4: all players paid, so confirm. If the hold ran out meanwhile, the booking fails with HOLD_EXPIRED
 * instead, and DoublesBookingFailed tells the participants to refund and release quota. Repeating it returns
 * the current outcome. Used by the orchestrator (REST) and by the Anthology saga (PaymentsCompleted).
 */
@ApplicationScoped
public class ConfirmDoublesBookingUseCase {

    static final String HOLD_EXPIRED = "HOLD_EXPIRED";

    private final BookingRepository bookings;
    private final CourtHolds holds;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    ConfirmDoublesBookingUseCase(BookingRepository bookings, CourtHolds holds, BookingEventPublisher events,
                                 SagaStepLog steps, Clock clock) {
        this.bookings = bookings;
        this.holds = holds;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public DoublesBookingResult handle(ConfirmDoublesBookingCommand command) {
        Booking booking = bookings.find(command.booking())
                .orElseThrow(() -> new BookingNotFoundException(command.booking()));
        if (booking.status() != BookingStatus.HELD) {
            return DoublesBookingResult.of(booking);
        }
        Instant now = clock.instant();
        Report confirmation = Report.done(booking.id().value(), Step.CONFIRM_BOOKING, now).sagaType(booking.sagaType());
        if (booking.holdExpired(now) || !holds.isHeldBy(booking.slot(), booking.id())) {
            booking.fail(HOLD_EXPIRED, now);
            holds.release(booking.slot(), booking.id());
            steps.record(confirmation.rejected(HOLD_EXPIRED));
            steps.record(Report.done(booking.id().value(), Step.FAIL_BOOKING, now).sagaType(booking.sagaType())
                    .because(HOLD_EXPIRED));
        } else {
            booking.confirm(now);
            steps.record(confirmation);
        }
        bookings.update(booking);
        events.publish(booking.pullEvents());
        return DoublesBookingResult.of(booking);
    }
}
