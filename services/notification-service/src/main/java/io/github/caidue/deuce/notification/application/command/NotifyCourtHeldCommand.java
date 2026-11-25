package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.UUID;

public record NotifyCourtHeldCommand(
        UUID bookingId, String playerId, String courtId, Instant startsAt, Instant holdExpiresAt) {}
