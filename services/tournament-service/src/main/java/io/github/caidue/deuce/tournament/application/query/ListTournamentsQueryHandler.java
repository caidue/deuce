package io.github.caidue.deuce.tournament.application.query;

import io.github.caidue.deuce.tournament.application.query.port.TournamentReadModel;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListTournamentsQueryHandler {

    private final TournamentReadModel tournaments;

    ListTournamentsQueryHandler(TournamentReadModel tournaments) {
        this.tournaments = tournaments;
    }

    public List<TournamentView> handle(ListTournamentsQuery query) {
        return tournaments.tournaments();
    }
}
