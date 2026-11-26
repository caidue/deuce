package io.github.caidue.deuce.payment.application.query.view;

import java.util.UUID;

public record PayoutView(UUID id, UUID reference, String payee, long amountCents, String status) {}
