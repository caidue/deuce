package io.github.caidue.deuce.orchestrator.application.command;

import java.util.UUID;

public record FailBookingCommand(UUID bookingId, String reason) {}
