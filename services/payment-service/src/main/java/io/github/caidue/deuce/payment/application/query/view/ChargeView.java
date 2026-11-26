package io.github.caidue.deuce.payment.application.query.view;

import java.util.UUID;

public record ChargeView(UUID id, UUID bookingId, String playerId, long amountCents, String status, long refundedCents) {}
