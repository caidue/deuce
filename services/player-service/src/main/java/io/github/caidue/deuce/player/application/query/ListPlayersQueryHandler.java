package io.github.caidue.deuce.player.application.query;

import io.github.caidue.deuce.player.application.query.port.PlayerReadModel;
import io.github.caidue.deuce.player.application.query.view.PlayerView;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.util.List;

@ApplicationScoped
public class ListPlayersQueryHandler {

    private final PlayerReadModel readModel;
    private final Clock clock;

    ListPlayersQueryHandler(PlayerReadModel readModel, Clock clock) {
        this.readModel = readModel;
        this.clock = clock;
    }

    public List<PlayerView> handle(ListPlayersQuery query) {
        return readModel.players(clock.instant());
    }
}
