package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.domain.QuotaRejection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Result of {@link ReserveQuotaUseCase}: reserved for all players, or rejected because of one. */
public record QuotaOutcome(UUID bookingId, List<String> playerIds, Optional<QuotaRejection> rejection) {

    public boolean reserved() {
        return rejection.isEmpty();
    }
}
