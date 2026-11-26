package io.github.caidue.deuce.payment.application.command.port;

import io.github.caidue.deuce.payment.domain.Payout;
import java.util.Optional;
import java.util.UUID;

public interface PayoutRepository {

    Optional<Payout> byIdempotencyKey(String idempotencyKey);

    void add(Payout payout);

    /** The payout to this payee for the reference, locked until the transaction ends. */
    Optional<Payout> lock(UUID reference, String payee);

    void save(Payout payout);
}
