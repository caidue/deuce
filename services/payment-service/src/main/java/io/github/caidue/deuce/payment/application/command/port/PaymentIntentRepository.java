package io.github.caidue.deuce.payment.application.command.port;

import io.github.caidue.deuce.payment.domain.PaymentIntent;
import java.util.UUID;

public interface PaymentIntentRepository {

    /** Loads the intent of the booking, creating an empty one, and locks it until the transaction ends. */
    PaymentIntent lockOrOpen(UUID bookingId);

    void save(PaymentIntent intent);
}
