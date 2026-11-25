package io.github.caidue.deuce.orchestrator.application.command;

import java.util.UUID;

public record RefundChargesCommand(UUID bookingId) {}
