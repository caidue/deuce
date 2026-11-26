package io.github.caidue.deuce.tournament.application.query.port;

import io.github.caidue.deuce.tournament.application.query.view.EntryListView;
import io.github.caidue.deuce.tournament.application.query.view.EntryView;
import java.util.Optional;
import java.util.UUID;

/**
 * The ranked entry lists in Redis (ADR 0017). Empty when Redis does not have the list (lost, dropped after a
 * rollback, or unreachable); then the database answers.
 */
public interface RankedEntryListReadModel {

    Optional<EntryListView> entryList(UUID tournamentId);

    /** Where an active entry stands; empty also for players who are not on the list. */
    Optional<EntryView> entry(UUID tournamentId, String playerId);
}
