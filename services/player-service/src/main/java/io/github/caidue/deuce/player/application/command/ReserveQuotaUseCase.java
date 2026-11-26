package io.github.caidue.deuce.player.application.command;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Saga step 2 over REST and Kafka (orchestrated sagas and Anthology): reserve quota for every player, all or nothing.
 * Idempotent per booking.
 */
@ApplicationScoped
public class ReserveQuotaUseCase {

    private final QuotaReserving reserving;

    ReserveQuotaUseCase(QuotaReserving reserving) {
        this.reserving = reserving;
    }

    @Transactional
    public QuotaOutcome handle(ReserveQuotaCommand command) {
        return reserving.reserve(command);
    }
}
