package io.github.caidue.deuce.player.application.query;

import io.github.caidue.deuce.player.application.query.port.PlayerReadModel;
import io.github.caidue.deuce.player.application.query.view.PlayerView;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.util.Optional;

@ApplicationScoped
public class GetPlayerQueryHandler {

    private final PlayerReadModel readModel;
    private final Clock clock;

    GetPlayerQueryHandler(PlayerReadModel readModel, Clock clock) {
        this.readModel = readModel;
        this.clock = clock;
    }

    public Optional<PlayerView> handle(GetPlayerQuery query) {
        return readModel.player(query.playerId(), clock.instant());
    }
}
