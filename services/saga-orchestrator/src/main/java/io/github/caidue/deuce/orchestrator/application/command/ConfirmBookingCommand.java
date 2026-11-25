package io.github.caidue.deuce.orchestrator.application.command;

import java.util.UUID;

public record ConfirmBookingCommand(UUID bookingId) {}
