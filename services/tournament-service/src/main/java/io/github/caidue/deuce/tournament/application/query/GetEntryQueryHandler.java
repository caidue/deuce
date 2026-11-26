package io.github.caidue.deuce.tournament.application.query;

import io.github.caidue.deuce.tournament.application.query.port.RankedEntryListReadModel;
import io.github.caidue.deuce.tournament.application.query.port.TournamentReadModel;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/**
 * "Where am I on the list?": one rank lookup in Redis. Withdrawn players, players who never entered, and lists
 * Redis does not have go to the database.
 */
@ApplicationScoped
public class GetEntryQueryHandler {

    private final RankedEntryListReadModel ranked;
    private final TournamentReadModel database;

    GetEntryQueryHandler(RankedEntryListReadModel ranked, TournamentReadModel database) {
        this.ranked = ranked;
        this.database = database;
    }

    public Optional<EntryView> handle(GetEntryQuery query) {
        return ranked.entry(query.tournamentId(), query.playerId())
                .or(() -> database.entry(query.tournamentId(), query.playerId()));
    }
}
