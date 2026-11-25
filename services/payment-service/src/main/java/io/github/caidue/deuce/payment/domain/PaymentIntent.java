package io.github.caidue.deuce.payment.domain;

import io.github.caidue.deuce.payment.domain.PaymentEvent.CapturedShare;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsCompleted;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsFailed;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Anthology saga (choreography): payment-service learns the shares from DoublesBookingRequested and that quota is
 * reserved from QuotaReserved. The two events come from different topics, in any order. The intent collects
 * both and is ready to charge once it knows the shares and the quota is reserved. A failed booking cancels it,
 * so a late QuotaReserved never charges anyone.
 */
public final class PaymentIntent {

    public enum Status {
        OPEN,
        COMPLETED,
        FAILED,
        CANCELLED
    }

    private final UUID bookingId;
    private String sagaType;
    private final List<Share> shares;
    private boolean quotaReserved;
    private Status status;
    private final List<PaymentEvent> events = new ArrayList<>();

    private PaymentIntent(UUID bookingId, String sagaType, List<Share> shares, boolean quotaReserved, Status status) {
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.sagaType = sagaType;
        this.shares = new ArrayList<>(shares);
        this.quotaReserved = quotaReserved;
        this.status = Objects.requireNonNull(status, "status");
    }

    public static PaymentIntent open(UUID bookingId) {
        return new PaymentIntent(bookingId, null, List.of(), false, Status.OPEN);
    }

    public static PaymentIntent restore(UUID bookingId, String sagaType, List<Share> shares, boolean quotaReserved,
                                        Status status) {
        return new PaymentIntent(bookingId, sagaType, shares, quotaReserved, status);
    }

    public void sharesRequested(String sagaType, List<Share> requested) {
        if (requested.isEmpty()) {
            throw new IllegalArgumentException("a booking has at least one share");
        }
        this.sagaType = sagaType;
        if (shares.isEmpty()) {
            shares.addAll(requested);
        }
    }

    public void quotaReserved(String sagaType) {
        if (this.sagaType == null) {
            this.sagaType = sagaType;
        }
        quotaReserved = true;
    }

    public boolean readyToCharge() {
        return status == Status.OPEN && quotaReserved && !shares.isEmpty();
    }

    public void completed(List<Charge> captured, Instant now) {
        requireOpen();
        status = Status.COMPLETED;
        events.add(new PaymentsCompleted(bookingId, sagaType,
                captured.stream().map(c -> new CapturedShare(c.id(), c.playerId(), c.amountCents())).toList(), now));
    }

    public void failed(String declinedPlayerId, Instant now) {
        requireOpen();
        status = Status.FAILED;
        events.add(new PaymentsFailed(bookingId, sagaType, declinedPlayerId, now));
    }

    /** The booking failed: never charge for it from now on. */
    public void cancel() {
        if (status == Status.OPEN) {
            status = Status.CANCELLED;
        }
    }

    public List<PaymentEvent> pullEvents() {
        List<PaymentEvent> pulled = List.copyOf(events);
        events.clear();
        return pulled;
    }

    private void requireOpen() {
        if (status != Status.OPEN) {
            throw new IllegalStateException("payment intent " + bookingId + " is " + status);
        }
    }

    public UUID bookingId() {
        return bookingId;
    }

    public String sagaType() {
        return sagaType;
    }

    public List<Share> shares() {
        return List.copyOf(shares);
    }

    public boolean isQuotaReserved() {
        return quotaReserved;
    }

    public Status status() {
        return status;
    }
}
