package io.github.caidue.deuce.payment.application.command.port;

import io.github.caidue.deuce.payment.domain.Charge;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChargeRepository {

    Optional<Charge> findByIdempotencyKey(String idempotencyKey);

    List<Charge> findByBooking(UUID bookingId);

    void save(Charge charge);
}
