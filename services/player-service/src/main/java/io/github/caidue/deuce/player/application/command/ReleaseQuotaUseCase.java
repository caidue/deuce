package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Compensation for saga step 2. Releasing an unknown or released reservation does nothing. */
@ApplicationScoped
public class ReleaseQuotaUseCase {

    private final QuotaReservationRepository reservations;

    ReleaseQuotaUseCase(QuotaReservationRepository reservations) {
        this.reservations = reservations;
    }

    @Transactional
    public void handle(ReleaseQuotaCommand command) {
        reservations.find(command.bookingId()).ifPresent(reservation -> {
            reservation.release();
            reservations.save(reservation);
        });
    }
}
