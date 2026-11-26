package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

public record ReversePayoutCommand(UUID reference, String payee, String idempotencyKey) {}
