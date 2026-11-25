package io.github.caidue.deuce.orchestrator.application.command;

import java.util.List;
import java.util.UUID;

public record ReserveQuotaCommand(UUID bookingId, List<String> playerIds) {}
