package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.player.domain.QuotaReservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.UUID;

/**
 * Compensation for saga step 2, shared by the use cases that release quota (not a use case itself). Releasing an
 * unknown or released reservation does nothing. Joins the caller's transaction, or runs in its own.
 */
@ApplicationScoped
public class QuotaReleasing {

    private final QuotaReservationRepository reservations;
    private final SagaStepLog steps;
    private final Clock clock;

    QuotaReleasing(QuotaReservationRepository reservations, SagaStepLog steps, Clock clock) {
        this.reservations = reservations;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public void release(UUID bookingId) {
        reservations.find(bookingId).ifPresent(reservation -> {
            boolean firstTime = reservation.status() == QuotaReservation.Status.ACTIVE;
            reservation.release();
            reservations.save(reservation);
            if (firstTime) {
                steps.record(Report.done(bookingId, Step.RELEASE_QUOTA, clock.instant()));
            }
        });
    }
}
