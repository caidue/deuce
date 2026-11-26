package io.github.caidue.deuce.orchestrator.application.saga;

import java.util.UUID;

/**
 * The sync orchestrated saga for a doubles booking, written by hand. Epic (atomic) and Fairy Tale (eventual) run
 * exactly this; they differ only in whether booking-service's client waits (ADR 0012): run the steps in order and,
 * when one says no, undo the earlier ones in reverse order. Plain, deterministic Java, so Temporal can replay it
 * and tests can run it with fake steps.
 *
 * <pre>
 * 1 hold slot ── 2 reserve quota ── 3 charge each share ── 4 confirm
 *       ▲               ▲                    ▲                  │ fails (hold expired)
 *       └ fail booking ◄┴─ release quota ◄───┴─ refund charges ◄┘
 * </pre>
 */
public final class EpicSaga {

    private final EpicSteps steps;

    public EpicSaga(EpicSteps steps) {
        this.steps = steps;
    }

    public SagaOutcome run(SagaRequest request) {
        UUID booking = request.bookingId();

        Hold hold = steps.holdSlot(request);
        if (!hold.held()) {
            return SagaOutcome.failed(booking, hold.rejection());
        }

        StepResult quota = steps.reserveQuota(booking, request.playerIds(), hold.slotEndsAt(), request.sagaType());
        if (!quota.succeeded()) {
            steps.failBooking(booking, "QUOTA_REJECTED");
            return SagaOutcome.failed(booking, "QUOTA_REJECTED");
        }

        for (ShareDue share : hold.shares()) {
            StepResult charge = steps.chargeShare(booking, share);
            if (!charge.succeeded()) {
                return compensatePaidSteps(booking, "PAYMENT_DECLINED");
            }
        }

        StepResult confirmation = steps.confirmBooking(booking);
        if (!confirmation.succeeded()) {
            return compensatePaidSteps(booking, confirmation.reason());
        }
        return SagaOutcome.confirmed(booking);
    }

    private SagaOutcome compensatePaidSteps(UUID booking, String reason) {
        steps.refundCharges(booking);
        steps.releaseQuota(booking);
        steps.failBooking(booking, reason);
        return SagaOutcome.failed(booking, reason);
    }
}
