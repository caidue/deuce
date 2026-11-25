package io.github.caidue.deuce.player.application.query;

import io.github.caidue.deuce.player.application.query.port.PlayerReadModel;
import io.github.caidue.deuce.player.application.query.view.PlayerView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListPlayersQueryHandler {

    private final PlayerReadModel readModel;

    ListPlayersQueryHandler(PlayerReadModel readModel) {
        this.readModel = readModel;
    }

    public List<PlayerView> handle(ListPlayersQuery query) {
        return readModel.players();
    }
}
