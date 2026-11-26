package io.github.caidue.deuce.coaching.adapter.in.temporal;

import io.github.caidue.deuce.coaching.application.command.CancelLessonCourtCommand;
import io.github.caidue.deuce.coaching.application.command.CloseLessonUseCase;
import io.github.caidue.deuce.coaching.application.command.CloseLessonCommand;
import io.github.caidue.deuce.coaching.application.command.ReverseLessonPayoutUseCase;
import io.github.caidue.deuce.coaching.application.command.ReverseLessonPayoutCommand;
import io.github.caidue.deuce.coaching.application.command.RefundLessonUseCase;
import io.github.caidue.deuce.coaching.application.command.RefundLessonCommand;
import io.github.caidue.deuce.coaching.application.command.CancelLessonCourtUseCase;
import io.github.caidue.deuce.coaching.application.command.ChargeLessonCommand;
import io.github.caidue.deuce.coaching.application.command.ChargeLessonUseCase;
import io.github.caidue.deuce.coaching.application.command.ConfirmLessonCourtCommand;
import io.github.caidue.deuce.coaching.application.command.ConfirmLessonCourtUseCase;
import io.github.caidue.deuce.coaching.application.command.FailLessonCommand;
import io.github.caidue.deuce.coaching.application.command.FailLessonUseCase;
import io.github.caidue.deuce.coaching.application.command.HoldLessonCourtCommand;
import io.github.caidue.deuce.coaching.application.command.HoldLessonCourtUseCase;
import io.github.caidue.deuce.coaching.application.command.MarkLessonBookedCommand;
import io.github.caidue.deuce.coaching.application.command.MarkLessonBookedUseCase;
import io.github.caidue.deuce.coaching.application.command.PayOutLessonCommand;
import io.github.caidue.deuce.coaching.application.command.PayOutLessonUseCase;
import io.github.caidue.deuce.coaching.application.command.SettleLessonCommand;
import io.github.caidue.deuce.coaching.application.command.SettleLessonUseCase;
import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.application.saga.StepResult;
import io.github.caidue.deuce.coaching.domain.PayoutDue;
import io.quarkiverse.temporal.TemporalActivity;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

/** Temporal drives these like REST drives a resource: each activity runs exactly one use case (ADR 0006). */
@TemporalActivity
@ApplicationScoped
public class LessonActivitiesImpl implements LessonActivities {

    private final HoldLessonCourtUseCase holdCourt;
    private final ConfirmLessonCourtUseCase confirmCourt;
    private final ChargeLessonUseCase charge;
    private final MarkLessonBookedUseCase markBooked;
    private final PayOutLessonUseCase payOut;
    private final SettleLessonUseCase settle;
    private final CancelLessonCourtUseCase cancelCourt;
    private final FailLessonUseCase fail;
    private final RefundLessonUseCase refund;
    private final ReverseLessonPayoutUseCase reversePayout;
    private final CloseLessonUseCase close;

    LessonActivitiesImpl(HoldLessonCourtUseCase holdCourt, ConfirmLessonCourtUseCase confirmCourt,
                         ChargeLessonUseCase charge, MarkLessonBookedUseCase markBooked, PayOutLessonUseCase payOut,
                         SettleLessonUseCase settle, CancelLessonCourtUseCase cancelCourt, FailLessonUseCase fail,
                         RefundLessonUseCase refund, ReverseLessonPayoutUseCase reversePayout, CloseLessonUseCase close) {
        this.holdCourt = holdCourt;
        this.confirmCourt = confirmCourt;
        this.charge = charge;
        this.markBooked = markBooked;
        this.payOut = payOut;
        this.settle = settle;
        this.cancelCourt = cancelCourt;
        this.fail = fail;
        this.refund = refund;
        this.reversePayout = reversePayout;
        this.close = close;
    }

    @Override
    public CourtHold holdCourt(LessonRequest request) {
        return holdCourt.handle(new HoldLessonCourtCommand(request));
    }

    @Override
    public StepResult confirmCourt(UUID lessonId, UUID bookingId) {
        return confirmCourt.handle(new ConfirmLessonCourtCommand(lessonId, bookingId));
    }

    @Override
    public StepResult chargePlayer(LessonRequest request, UUID bookingId) {
        return charge.handle(new ChargeLessonCommand(request, bookingId));
    }

    @Override
    public void markBooked(UUID lessonId) {
        markBooked.handle(new MarkLessonBookedCommand(lessonId));
    }

    @Override
    public void payOut(UUID lessonId, PayoutDue payout) {
        payOut.handle(new PayOutLessonCommand(lessonId, payout));
    }

    @Override
    public void markSettled(UUID lessonId) {
        settle.handle(new SettleLessonCommand(lessonId));
    }

    @Override
    public void cancelCourt(UUID lessonId, UUID bookingId, String reason) {
        cancelCourt.handle(new CancelLessonCourtCommand(lessonId, bookingId, reason));
    }

    @Override
    public void failLesson(UUID lessonId, String reason) {
        fail.handle(new FailLessonCommand(lessonId, reason));
    }

    @Override
    public void refundPlayer(UUID lessonId, UUID bookingId, long refundCents) {
        refund.handle(new RefundLessonCommand(lessonId, bookingId, refundCents));
    }

    @Override
    public void reversePayout(UUID lessonId, PayoutDue payout) {
        reversePayout.handle(new ReverseLessonPayoutCommand(lessonId, payout));
    }

    @Override
    public void closeLesson(UUID lessonId) {
        close.handle(new CloseLessonCommand(lessonId));
    }
}
