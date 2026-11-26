package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

public record PayOutCommand(UUID reference, String payee, long amountCents, String idempotencyKey) {}
