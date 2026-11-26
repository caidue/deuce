package io.github.caidue.deuce.notification.application.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotifyRainedOutCommand(UUID bookingId, List<String> playerIds, String courtId, Instant startsAt) {}
