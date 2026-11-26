package io.github.caidue.deuce.player.application.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Reserve quota for the players of a booking whose slot ends at slotEndsAt. */
public record ReserveQuotaCommand(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {}
