package io.github.caidue.deuce.player.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Facts about quota, published so that choreographed sagas can react. */
public sealed interface QuotaEvent {

    UUID bookingId();

    String sagaType();

    Instant occurredAt();

    record QuotaReserved(UUID bookingId, String sagaType, List<String> playerIds, Instant occurredAt)
            implements QuotaEvent {}

    record QuotaRejected(UUID bookingId, String sagaType, QuotaRejection rejection, Instant occurredAt)
            implements QuotaEvent {}
}
