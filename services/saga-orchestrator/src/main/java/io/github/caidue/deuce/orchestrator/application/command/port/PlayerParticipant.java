package io.github.caidue.deuce.orchestrator.application.command.port;

import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** player-service as a saga participant (contracts/openapi/player-service.yaml). */
public interface PlayerParticipant {

    StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType);

    void releaseQuota(UUID bookingId);
}
