package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.PaymentIntentRepository;
import io.github.caidue.deuce.payment.domain.PaymentIntent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/**
 * Compensation for saga step 3: refund every captured charge of the booking and make sure nothing is charged
 * for it afterwards (a late QuotaReserved in the Anthology saga). Repeating it refunds nothing more.
 */
@ApplicationScoped
public class RefundBookingUseCase {

    private final Charging charging;
    private final PaymentIntentRepository intents;

    RefundBookingUseCase(Charging charging, PaymentIntentRepository intents) {
        this.charging = charging;
        this.intents = intents;
    }

    @Transactional
    public int handle(RefundBookingCommand command) {
        PaymentIntent intent = intents.lockOrOpen(command.bookingId());
        intent.cancel();
        intents.save(intent);
        return command.amountCents().isPresent()
                ? charging.refundUpTo(command.bookingId(), command.amountCents().getAsLong(), null)
                : charging.refundAll(command.bookingId(), null);
    }
}
