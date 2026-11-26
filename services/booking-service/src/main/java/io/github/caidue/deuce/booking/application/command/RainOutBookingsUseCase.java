package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.application.command.port.IndoorWaitlist;
import io.github.caidue.deuce.booking.application.command.port.RainForecast;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog.Step;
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
    private final RainForecast forecast;
    private final BookingEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    RainOutBookingsUseCase(BookingRepository bookings, IndoorWaitlist waitlist, RainForecast forecast,
                           BookingEventPublisher events, SagaStepLog steps, Clock clock) {
        this.bookings = bookings;
        this.waitlist = waitlist;
        this.forecast = forecast;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public int handle(RainOutBookingsCommand command) {
        Instant now = clock.instant();
        forecast.add(command.from(), command.until());   // from now on, no outdoor court can be held in it
        List<Booking> hit = bookings.confirmedOutdoorStartingIn(command.from(), command.until());
        for (Booking booking : hit) {
            booking.rainOut(now);
            bookings.update(booking);
            events.publish(booking.pullEvents());
            report(booking, Step.RAIN_OUT, now);
            // The hold expiry is set when the booking was made, so it orders the waitlist by booking time.
            waitlist.join(booking.slot().startsAt(), booking.id(), booking.holdExpiresAt());
        }
        return hit.size();
    }

    /** Only doubles bookings belong to a saga the lab follows. */
    private void report(Booking booking, Step step, Instant at) {
        if (booking.sagaType() != null) {
            steps.record(Report.done(booking.id().value(), step, at).sagaType(booking.sagaType()).because("RAINED_OUT"));
        }
    }
}
