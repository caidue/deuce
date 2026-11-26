package io.github.caidue.deuce.tournament.application.command.port;

import io.github.caidue.deuce.tournament.domain.Tournament;

/**
 * The ranked entry lists the reads are served from (Redis, ADR 0017). Written while the tournament is locked,
 * so the last write is always the latest state. If the transaction then rolls back, the list is dropped and reads
 * fall back to the database until the next change.
 */
public interface EntryLists {

    void replace(Tournament tournament);
}
