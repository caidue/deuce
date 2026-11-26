package io.github.caidue.deuce.tournament.application.command.port;

import io.github.caidue.deuce.tournament.domain.EntryChange;
import io.github.caidue.deuce.tournament.domain.Tournament;
import java.time.Instant;
import java.util.List;

public interface TournamentEventPublisher {

    /** One TournamentEntryChanged per change, through the outbox (ADR 0009). */
    void entriesChanged(Tournament tournament, List<EntryChange> changes, Instant at);
}
