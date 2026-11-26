package io.github.caidue.deuce.payment.application.command;

import java.util.UUID;

import java.util.OptionalLong;

/** {@code amountCents}: refund at most this much (ADR 0022); empty refunds everything. */
public record RefundBookingCommand(UUID bookingId, OptionalLong amountCents) {

    public RefundBookingCommand(UUID bookingId) {
        this(bookingId, OptionalLong.empty());
    }
}
