package io.github.caidue.deuce.tournament.application.command.port;

import io.github.caidue.deuce.tournament.domain.Entry;
import io.github.caidue.deuce.tournament.domain.Tournament;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface Tournaments {

    void add(Tournament tournament);

    /**
     * Loads the tournament with its active entries and locks it until the transaction ends, so two entries or
     * withdrawals of one tournament are decided one after the other.
     */
    Optional<Tournament> lock(UUID tournamentId);

    /** Stores the new entry and the tournament's next sequence number. */
    void entered(Tournament tournament, Entry entry, Instant at);

    void withdrew(UUID tournamentId, String playerId, Instant at);
}
