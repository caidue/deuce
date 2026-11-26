package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** {@code rainedOut}: the booking was cancelled because it rained and no indoor court freed up. */
public record NotifyCancelledCommand(
        UUID bookingId, List<String> playerIds, String courtId, Instant startsAt, boolean rainedOut) {}
