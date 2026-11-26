package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.PlayerParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga step 2 (Temporal activity): player-service reserves quota for all players. */
@ApplicationScoped
public class ReserveQuotaUseCase {

    static final String SAGA_TYPE = "epic";

    private final PlayerParticipant players;

    ReserveQuotaUseCase(PlayerParticipant players) {
        this.players = players;
    }

    public StepResult handle(ReserveQuotaCommand command) {
        return players.reserveQuota(command.bookingId(), command.playerIds(), command.slotEndsAt(), SAGA_TYPE);
    }
}
