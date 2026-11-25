package io.github.caidue.deuce.orchestrator.application.command;

import io.github.caidue.deuce.orchestrator.application.command.port.PlayerParticipant;
import jakarta.enterprise.context.ApplicationScoped;

/** Epic saga compensation (Temporal activity): player-service releases the quota. */
@ApplicationScoped
public class ReleaseQuotaUseCase {

    private final PlayerParticipant players;

    ReleaseQuotaUseCase(PlayerParticipant players) {
        this.players = players;
    }

    public void handle(ReleaseQuotaCommand command) {
        players.releaseQuota(command.bookingId());
    }
}
