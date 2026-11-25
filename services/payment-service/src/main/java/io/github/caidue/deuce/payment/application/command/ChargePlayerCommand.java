package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

public record ChargePlayerCommand(UUID bookingId, String playerId, long amountCents, String idempotencyKey) {}
