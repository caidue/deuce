package io.github.caidue.deuce.player.application.command;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Compensation for saga step 2 over REST and Kafka. Releasing an unknown or released reservation does nothing. */
@ApplicationScoped
public class ReleaseQuotaUseCase {

    private final QuotaReleasing releasing;

    ReleaseQuotaUseCase(QuotaReleasing releasing) {
        this.releasing = releasing;
    }

    @Transactional
    public void handle(ReleaseQuotaCommand command) {
        releasing.release(command.bookingId());
    }
}
