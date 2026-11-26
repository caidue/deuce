package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Refund;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.RefundRequest;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.RefundsResource;
import io.github.caidue.deuce.payment.application.command.RefundBookingCommand;
import io.github.caidue.deuce.payment.application.command.RefundBookingUseCase;
import java.util.OptionalLong;

public class RefundsApi implements RefundsResource {

    private final RefundBookingUseCase refundBooking;

    RefundsApi(RefundBookingUseCase refundBooking) {
        this.refundBooking = refundBooking;
    }

    @Override
    public Refund refund(RefundRequest request) {
        int refunded = refundBooking.handle(new RefundBookingCommand(request.getBookingId(),
                request.getAmountCents() == null ? OptionalLong.empty() : OptionalLong.of(request.getAmountCents())));
        return new Refund().bookingId(request.getBookingId()).refundedCharges(refunded);
    }
}
