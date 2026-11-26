package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.ChargeRepository;
import io.github.caidue.deuce.payment.application.command.port.PaymentEventPublisher;
import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.application.command.port.PaymentProvider;
import io.github.caidue.deuce.payment.application.command.port.ProviderResult;
import io.github.caidue.deuce.payment.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.payment.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.payment.application.command.port.SagaStepLog;
import io.github.caidue.deuce.payment.domain.Charge;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import io.github.caidue.deuce.payment.domain.Share;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Charging and refunding, shared by the use cases (not a use case itself). Each method joins the caller's
 * transaction, or runs in its own (the sync choreography commits every charge before it calls on). The idempotency key makes every
 * charge happen at most once, however often a saga step is retried or an event is redelivered.
 */
@ApplicationScoped
public class Charging {

    private final PaymentProvider provider;
    private final ChargeRepository charges;
    private final PaymentIntentRepository intents;
    private final PaymentEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    Charging(PaymentProvider provider, ChargeRepository charges, PaymentIntentRepository intents,
             PaymentEventPublisher events, SagaStepLog steps, Clock clock) {
        this.provider = provider;
        this.charges = charges;
        this.intents = intents;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    /** Charges once per idempotency key; a repeated call returns the first result. */
    @Transactional
    public Charge chargeOnce(UUID bookingId, String playerId, long amountCents, String idempotencyKey) {
        return charges.findByIdempotencyKey(idempotencyKey).orElseGet(() -> {
            ProviderResult result = provider.charge(idempotencyKey, playerId, amountCents);
            Charge charge = result.approved()
                    ? Charge.captured(bookingId, playerId, amountCents, idempotencyKey, result.reference())
                    : Charge.declined(bookingId, playerId, amountCents, idempotencyKey);
            charges.save(charge);
            Report step = Report.done(bookingId, Step.CHARGE_SHARE, clock.instant()).player(playerId, amountCents);
            steps.record(result.approved() ? step : step.rejected("DECLINED"));
            return charge;
        });
    }

    /** Refunds every captured charge of the booking and returns how many were refunded. reason may be null. */
    @Transactional
    public int refundAll(UUID bookingId, String reason) {
        int refunded = 0;
        for (Charge charge : charges.findByBooking(bookingId)) {
            if (charge.isCaptured()) {
                provider.refund(charge.providerReference());
                charge.refunded();
                charges.save(charge);
                steps.record(Report.done(bookingId, Step.REFUND_SHARE, clock.instant())
                        .player(charge.playerId(), charge.amountCents()).because(reason));
                refunded++;
            }
        }
        return refunded;
    }

    /**
     * Refunds at most {@code limitCents} of the booking's captured charges (ADR 0022), a charge at most once: a repeated
     * call refunds nothing more. Returns how many charges were refunded, fully or in part.
     */
    @Transactional
    public int refundUpTo(UUID bookingId, long limitCents, String reason) {
        int refunded = 0;
        long left = limitCents;
        for (Charge charge : charges.findByBooking(bookingId)) {
            if (charge.isCaptured() && left > 0) {
                long cents = Math.min(left, charge.amountCents());
                provider.refund(charge.providerReference(), cents);
                if (cents == charge.amountCents()) {
                    charge.refunded();
                } else {
                    charge.refundedPartly(cents);
                }
                charges.save(charge);
                steps.record(Report.done(bookingId, Step.REFUND_SHARE, clock.instant())
                        .player(charge.playerId(), cents).because(reason));
                left -= cents;
                refunded++;
            }
        }
        return refunded;
    }

    /** Anthology: once the intent knows the shares and the quota is reserved, charge all shares or none. */
    public void collectIfReady(PaymentIntent intent) {
        if (intent.readyToCharge()) {
            List<Charge> captured = new ArrayList<>();
            for (Share share : intent.shares()) {
                Charge charge = chargeOnce(intent.bookingId(), share.playerId(), share.amountCents(),
                        intent.bookingId() + ":" + share.playerId());
                if (!charge.isCaptured()) {
                    refundAll(intent.bookingId(), "PAYMENT_DECLINED");
                    intent.failed(share.playerId(), clock.instant());
                    break;
                }
                captured.add(charge);
            }
            if (intent.status() == PaymentIntent.Status.OPEN) {
                intent.completed(captured, clock.instant());
            }
        }
        intents.save(intent);
        events.publish(intent.pullEvents());
    }
}
