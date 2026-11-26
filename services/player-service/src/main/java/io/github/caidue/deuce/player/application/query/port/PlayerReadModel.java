package io.github.caidue.deuce.player.application.query.port;

import io.github.caidue.deuce.player.application.query.view.PlayerView;
import io.github.caidue.deuce.player.application.query.view.QuotaReservationView;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlayerReadModel {

    /** All players with their open bookings at the given time. */
    List<PlayerView> players(Instant now);

    /** One player with their open bookings at the given time. */
    Optional<PlayerView> player(String playerId, Instant now);

    Optional<QuotaReservationView> reservation(UUID bookingId);
}
