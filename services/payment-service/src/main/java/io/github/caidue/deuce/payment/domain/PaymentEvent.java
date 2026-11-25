package io.github.caidue.deuce.payment.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public sealed interface PaymentEvent {

    UUID bookingId();

    String sagaType();

    Instant occurredAt();

    record PaymentsCompleted(UUID bookingId, String sagaType, List<CapturedShare> charges, Instant occurredAt)
            implements PaymentEvent {}

    record PaymentsFailed(UUID bookingId, String sagaType, String declinedPlayerId, Instant occurredAt)
            implements PaymentEvent {}

    record CapturedShare(UUID chargeId, String playerId, long amountCents) {}
}
