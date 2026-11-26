package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog;
import io.github.caidue.deuce.player.domain.QuotaReservation;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;

/** Compensation for saga step 2. Releasing an unknown or released reservation does nothing. */
@ApplicationScoped
public class ReleaseQuotaUseCase {

    private final QuotaReservationRepository reservations;
    private final SagaStepLog steps;
    private final Clock clock;

    ReleaseQuotaUseCase(QuotaReservationRepository reservations, SagaStepLog steps, Clock clock) {
        this.reservations = reservations;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public void handle(ReleaseQuotaCommand command) {
        reservations.find(command.bookingId()).ifPresent(reservation -> {
            boolean firstTime = reservation.status() == QuotaReservation.Status.ACTIVE;
            reservation.release();
            reservations.save(reservation);
            if (firstTime) {
                steps.record(Report.done(command.bookingId(), Step.RELEASE_QUOTA, clock.instant()));
            }
        });
    }
}
