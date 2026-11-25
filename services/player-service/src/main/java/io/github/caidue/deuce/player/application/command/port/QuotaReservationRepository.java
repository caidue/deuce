package io.github.caidue.deuce.player.application.command.port;

import io.github.caidue.deuce.player.domain.QuotaReservation;
import java.util.Optional;
import java.util.UUID;

public interface QuotaReservationRepository {

    Optional<QuotaReservation> find(UUID bookingId);

    void save(QuotaReservation reservation);
}
