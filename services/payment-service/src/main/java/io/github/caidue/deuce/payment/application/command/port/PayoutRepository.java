package io.github.caidue.deuce.payment.application.command.port;

import io.github.caidue.deuce.payment.domain.Payout;
import java.util.Optional;

public interface PayoutRepository {

    Optional<Payout> byIdempotencyKey(String idempotencyKey);

    void add(Payout payout);
}
