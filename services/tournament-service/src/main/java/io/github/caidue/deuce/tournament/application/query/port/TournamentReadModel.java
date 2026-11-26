package io.github.caidue.deuce.tournament.application.query.port;

import io.github.caidue.deuce.tournament.application.query.view.EntryListView;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The database (ADR 0007): plain SQL, the truth. */
public interface TournamentReadModel {

    /** Tournaments, the next one first. */
    List<TournamentView> tournaments();

    Optional<EntryListView> entryList(UUID tournamentId);

    /** Where the player stands; withdrawn if their latest entry was withdrawn; empty if they never entered. */
    Optional<EntryView> entry(UUID tournamentId, String playerId);
}
