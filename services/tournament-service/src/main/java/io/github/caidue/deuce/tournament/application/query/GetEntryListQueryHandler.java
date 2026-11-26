package io.github.caidue.deuce.tournament.application.query;

import io.github.caidue.deuce.tournament.application.query.port.RankedEntryListReadModel;
import io.github.caidue.deuce.tournament.application.query.port.TournamentReadModel;
import io.github.caidue.deuce.tournament.application.query.view.EntryListView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

/** Draw and waitlist from Redis, or from the database when Redis does not have them. */
@ApplicationScoped
public class GetEntryListQueryHandler {

    private final RankedEntryListReadModel ranked;
    private final TournamentReadModel database;

    GetEntryListQueryHandler(RankedEntryListReadModel ranked, TournamentReadModel database) {
        this.ranked = ranked;
        this.database = database;
    }

    public Optional<EntryListView> handle(GetEntryListQuery query) {
        return ranked.entryList(query.tournamentId()).or(() -> database.entryList(query.tournamentId()));
    }
}
