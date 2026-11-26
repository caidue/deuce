package io.github.caidue.deuce.orchestrator.application.saga;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The async orchestrated sagas for a doubles booking that booking-service already holds (ADR 0012), written by hand:
 * the orchestrator sends commands over Kafka and waits for the participants' events.
 *
 * <ul>
 *   <li>Fantasy Fiction (atomic, booking-service's client waits): quota, then payment, then confirmation.</li>
 *   <li>Parallel (eventual): quota and payment are commanded at the same time, then the confirmation. Faster, but a
 *       refused quota now costs a full round of charges and refunds.</li>
 * </ul>
 *
 * Every answer has a deadline. A participant that stays silent is treated like one that refused: compensate
 * everything that may have happened (all compensations are idempotent) and fail the booking.
 */
public final class AsyncSaga {

    static final Set<String> QUOTA_ANSWERS = Set.of("QuotaReserved", "QuotaRejected");
    static final Set<String> PAYMENT_ANSWERS = Set.of("PaymentsCompleted", "PaymentsFailed");
    static final Set<String> BOOKING_ANSWERS = Set.of("DoublesBookingConfirmed", "DoublesBookingFailed");

    private final AsyncSteps steps;
    private final Duration answerTimeout;

    public AsyncSaga(AsyncSteps steps, Duration answerTimeout) {
        this.steps = steps;
        this.answerTimeout = answerTimeout;
    }

    public SagaOutcome run(AsyncSagaRequest request) {
        UUID booking = request.bookingId();
        steps.send(ParticipantCommand.RESERVE_QUOTA, null);
        if (request.parallel()) {
            steps.send(ParticipantCommand.CHARGE_SHARES, null);
        }
        Optional<Reply> quota = steps.await(QUOTA_ANSWERS, answerTimeout);
        boolean quotaReserved = quota.filter(r -> r.is("QuotaReserved")).isPresent();
        boolean paymentCommanded = request.parallel() || quotaReserved;
        if (!request.parallel() && quotaReserved) {
            steps.send(ParticipantCommand.CHARGE_SHARES, null);
        }
        Optional<Reply> payment = paymentCommanded ? steps.await(PAYMENT_ANSWERS, answerTimeout) : Optional.empty();
        boolean paid = payment.filter(r -> r.is("PaymentsCompleted")).isPresent();

        if (!quotaReserved || !paid) {
            String reason = quota.isEmpty() || (paymentCommanded && payment.isEmpty()) ? "TIMED_OUT"
                    : !quotaReserved ? "QUOTA_REJECTED" : "PAYMENT_DECLINED";
            // Release unless the quota was refused; refund unless no charge was commanded or payment refunded itself.
            return compensate(booking, reason, quota.isEmpty() || quotaReserved,
                    paymentCommanded && (payment.isEmpty() || paid));
        }

        steps.send(ParticipantCommand.CONFIRM_BOOKING, null);
        Optional<Reply> confirmation = steps.await(BOOKING_ANSWERS, answerTimeout);
        if (confirmation.filter(r -> r.is("DoublesBookingConfirmed")).isPresent()) {
            return SagaOutcome.confirmed(booking);
        }
        String reason = confirmation.map(Reply::reason).orElse("TIMED_OUT");
        return compensate(booking, reason, true, true);
    }

    /** Undoes what may have happened, newest first; failing the booking releases the hold. */
    private SagaOutcome compensate(UUID booking, String reason, boolean releaseQuota, boolean refund) {
        if (refund) {
            steps.send(ParticipantCommand.REFUND_BOOKING, reason);
        }
        if (releaseQuota) {
            steps.send(ParticipantCommand.RELEASE_QUOTA, reason);
        }
        steps.send(ParticipantCommand.FAIL_BOOKING, reason);
        steps.await(Set.of("DoublesBookingFailed"), answerTimeout);
        return SagaOutcome.failed(booking, reason);
    }
}
