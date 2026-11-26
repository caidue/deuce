package io.github.caidue.deuce.payment.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Money paid out to a payee for a reference (a lesson, ADR 0018). Only paid payouts exist; a cancelled lesson takes
 * them back (REVERSED, ADR 0021).
 */
public final class Payout {

    public enum Status {
        PAID,
        REVERSED
    }

    private final UUID id;
    private final UUID reference;
    private final String payee;
    private final long amountCents;
    private final String idempotencyKey;
    private final String providerReference;
    private final Instant paidAt;
    private Status status;
    private Instant reversedAt;
    private String reversalReference;

    public Payout(UUID id, UUID reference, String payee, long amountCents, String idempotencyKey,
                  String providerReference, Instant paidAt) {
        this(id, reference, payee, amountCents, idempotencyKey, providerReference, paidAt, Status.PAID, null, null);
    }

    private Payout(UUID id, UUID reference, String payee, long amountCents, String idempotencyKey,
                   String providerReference, Instant paidAt, Status status, Instant reversedAt, String reversalReference) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("a payout must be positive");
        }
        this.id = Objects.requireNonNull(id, "id");
        this.reference = Objects.requireNonNull(reference, "reference");
        this.payee = Objects.requireNonNull(payee, "payee");
        this.amountCents = amountCents;
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        this.providerReference = Objects.requireNonNull(providerReference, "providerReference");
        this.paidAt = Objects.requireNonNull(paidAt, "paidAt");
        this.status = Objects.requireNonNull(status, "status");
        this.reversedAt = reversedAt;
        this.reversalReference = reversalReference;
    }

    public static Payout restore(UUID id, UUID reference, String payee, long amountCents, String idempotencyKey,
                                 String providerReference, Instant paidAt, Status status, Instant reversedAt,
                                 String reversalReference) {
        return new Payout(id, reference, payee, amountCents, idempotencyKey, providerReference, paidAt, status,
                reversedAt, reversalReference);
    }

    /** The provider took the money back from the payee. Taking it back twice changes nothing. */
    public void reversed(String providerReference, Instant at) {
        if (status == Status.REVERSED) {
            return;
        }
        status = Status.REVERSED;
        reversedAt = Objects.requireNonNull(at, "at");
        reversalReference = Objects.requireNonNull(providerReference, "providerReference");
    }

    public boolean isReversed() {
        return status == Status.REVERSED;
    }

    public UUID id() {
        return id;
    }

    public UUID reference() {
        return reference;
    }

    public String payee() {
        return payee;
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

    public Instant paidAt() {
        return paidAt;
    }

    public Status status() {
        return status;
    }

    public Instant reversedAt() {
        return reversedAt;
    }

    public String reversalReference() {
        return reversalReference;
    }
}
