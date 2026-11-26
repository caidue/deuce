package io.github.caidue.deuce.orchestrator.application.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReserveQuotaCommand(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {}
