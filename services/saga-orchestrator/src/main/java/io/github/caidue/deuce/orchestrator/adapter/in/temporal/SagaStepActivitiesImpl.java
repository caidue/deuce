package io.github.caidue.deuce.orchestrator.adapter.in.temporal;

import io.github.caidue.deuce.orchestrator.application.command.ChargeShareCommand;
import io.github.caidue.deuce.orchestrator.application.command.ChargeShareUseCase;
import io.github.caidue.deuce.orchestrator.application.command.ConfirmBookingCommand;
import io.github.caidue.deuce.orchestrator.application.command.ConfirmBookingUseCase;
import io.github.caidue.deuce.orchestrator.application.command.FailBookingCommand;
import io.github.caidue.deuce.orchestrator.application.command.FailBookingUseCase;
import io.github.caidue.deuce.orchestrator.application.command.HoldSlotCommand;
import io.github.caidue.deuce.orchestrator.application.command.HoldSlotUseCase;
import io.github.caidue.deuce.orchestrator.application.command.RefundChargesCommand;
import io.github.caidue.deuce.orchestrator.application.command.RefundChargesUseCase;
import io.github.caidue.deuce.orchestrator.application.command.ReleaseQuotaCommand;
import io.github.caidue.deuce.orchestrator.application.command.ReleaseQuotaUseCase;
import io.github.caidue.deuce.orchestrator.application.command.ReserveQuotaCommand;
import io.github.caidue.deuce.orchestrator.application.command.ReserveQuotaUseCase;
import io.github.caidue.deuce.orchestrator.application.saga.Hold;
import io.github.caidue.deuce.orchestrator.application.saga.SagaRequest;
import io.github.caidue.deuce.orchestrator.application.saga.ShareDue;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import io.quarkiverse.temporal.TemporalActivity;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Temporal drives these like REST drives a resource: each activity runs exactly one use case (ADR 0006). */
@TemporalActivity
@ApplicationScoped
public class SagaStepActivitiesImpl implements SagaStepActivities {

    private final HoldSlotUseCase holdSlot;
    private final ReserveQuotaUseCase reserveQuota;
    private final ChargeShareUseCase chargeShare;
    private final ConfirmBookingUseCase confirmBooking;
    private final RefundChargesUseCase refundCharges;
    private final ReleaseQuotaUseCase releaseQuota;
    private final FailBookingUseCase failBooking;

    SagaStepActivitiesImpl(HoldSlotUseCase holdSlot, ReserveQuotaUseCase reserveQuota, ChargeShareUseCase chargeShare,
                           ConfirmBookingUseCase confirmBooking, RefundChargesUseCase refundCharges,
                           ReleaseQuotaUseCase releaseQuota, FailBookingUseCase failBooking) {
        this.holdSlot = holdSlot;
        this.reserveQuota = reserveQuota;
        this.chargeShare = chargeShare;
        this.confirmBooking = confirmBooking;
        this.refundCharges = refundCharges;
        this.releaseQuota = releaseQuota;
        this.failBooking = failBooking;
    }

    @Override
    public Hold holdSlot(SagaRequest request) {
        return holdSlot.handle(new HoldSlotCommand(request));
    }

    @Override
    public StepResult reserveQuota(UUID bookingId, List<String> playerIds, Instant slotEndsAt, String sagaType) {
        return reserveQuota.handle(new ReserveQuotaCommand(bookingId, playerIds, slotEndsAt, sagaType));
    }

    @Override
    public StepResult chargeShare(UUID bookingId, ShareDue share) {
        return chargeShare.handle(new ChargeShareCommand(bookingId, share));
    }

    @Override
    public StepResult confirmBooking(UUID bookingId) {
        return confirmBooking.handle(new ConfirmBookingCommand(bookingId));
    }

    @Override
    public void refundCharges(UUID bookingId) {
        refundCharges.handle(new RefundChargesCommand(bookingId));
    }

    @Override
    public void releaseQuota(UUID bookingId) {
        releaseQuota.handle(new ReleaseQuotaCommand(bookingId));
    }

    @Override
    public void failBooking(UUID bookingId, String reason) {
        failBooking.handle(new FailBookingCommand(bookingId, reason));
    }
}
