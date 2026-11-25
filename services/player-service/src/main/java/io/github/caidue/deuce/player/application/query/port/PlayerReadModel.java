package io.github.caidue.deuce.player.application.query.port;

import io.github.caidue.deuce.player.application.query.view.PlayerView;
import io.github.caidue.deuce.player.application.query.view.QuotaReservationView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlayerReadModel {

    List<PlayerView> players();

    Optional<QuotaReservationView> reservation(UUID bookingId);
}
