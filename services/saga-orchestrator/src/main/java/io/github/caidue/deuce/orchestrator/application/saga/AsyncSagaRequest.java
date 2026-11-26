package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A doubles booking booking-service already holds, to finish as an async orchestrated saga (Fantasy Fiction or
 * Parallel, ADR 0012). The booking id names the saga.
 */
public record AsyncSagaRequest(UUID bookingId, String sagaType, List<String> playerIds, Instant slotEndsAt,
                               List<ShareDue> shares) {

    public boolean parallel() {
        return "parallel".equals(sagaType);
    }
}
