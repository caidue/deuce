package io.github.caidue.deuce.payment.domain;

import java.util.Objects;
import java.util.UUID;

/** One player's share of a booking, as charged at the payment provider. */
public final class Charge {

    public enum Status {
        CAPTURED,
        DECLINED,
        REFUNDED
    }

    private final UUID id;
    private final UUID bookingId;
    private final String playerId;
    private final long amountCents;
    private final String idempotencyKey;
    private final String providerReference;
    private Status status;

    private Charge(UUID id, UUID bookingId, String playerId, long amountCents, String idempotencyKey,
                   String providerReference, Status status) {
        this.id = Objects.requireNonNull(id, "id");
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.amountCents = amountCents;
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.providerReference = providerReference;
        this.status = Objects.requireNonNull(status, "status");
        if (amountCents <= 0) {
            throw new IllegalArgumentException("a charge must be positive");
        }
    }

    public static Charge captured(UUID bookingId, String playerId, long amountCents, String idempotencyKey,
                                  String providerReference) {
        return new Charge(UUID.randomUUID(), bookingId, playerId, amountCents, idempotencyKey,
                Objects.requireNonNull(providerReference, "providerReference"), Status.CAPTURED);
    }

    public static Charge declined(UUID bookingId, String playerId, long amountCents, String idempotencyKey) {
        return new Charge(UUID.randomUUID(), bookingId, playerId, amountCents, idempotencyKey, null, Status.DECLINED);
    }

    public static Charge restore(UUID id, UUID bookingId, String playerId, long amountCents, String idempotencyKey,
                                 String providerReference, Status status) {
        return new Charge(id, bookingId, playerId, amountCents, idempotencyKey, providerReference, status);
    }

    /** Marks the charge refunded. Only captured charges can be refunded. */
    public void refunded() {
        if (status != Status.CAPTURED) {
            throw new IllegalStateException("only captured charges can be refunded, " + id + " is " + status);
        }
        status = Status.REFUNDED;
    }

    public boolean isCaptured() {
        return status == Status.CAPTURED;
    }

    public UUID id() {
        return id;
    }

    public UUID bookingId() {
        return bookingId;
    }

    public String playerId() {
        return playerId;
    }

    public long amountCents() {
        return amountCents;
    }

    public String idempotencyKey() {
        return idempotencyKey;
    }

    public String providerReference() {
        return providerReference;
    }

    public Status status() {
        return status;
    }
}
