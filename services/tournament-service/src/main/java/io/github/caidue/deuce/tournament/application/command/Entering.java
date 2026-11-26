package io.github.caidue.deuce.tournament.application.command;

import io.github.caidue.deuce.tournament.application.command.port.EntryLists;
import io.github.caidue.deuce.tournament.application.command.port.TournamentEventPublisher;
import io.github.caidue.deuce.tournament.application.command.port.Tournaments;
import io.github.caidue.deuce.tournament.domain.EntryChange;
import io.github.caidue.deuce.tournament.domain.EntryRefused;
import io.github.caidue.deuce.tournament.domain.Entrant;
import io.github.caidue.deuce.tournament.domain.Tournament;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.UUID;

/**
 * The decision of an entry, in its own transaction: player-service has answered before it starts, so no lock is
 * held across a remote call.
 */
@ApplicationScoped
public class Entering {

    private final Tournaments tournaments;
    private final EntryLists entryLists;
    private final TournamentEventPublisher events;

    Entering(Tournaments tournaments, EntryLists entryLists, TournamentEventPublisher events) {
        this.tournaments = tournaments;
        this.entryLists = entryLists;
        this.events = events;
    }

    @Transactional
    public EntryOutcome enter(UUID tournamentId, Entrant entrant, Instant now) {
        Tournament tournament = tournaments.lock(tournamentId).orElseThrow(() -> new EntryRefused(
                EntryRefused.Reason.TOURNAMENT_NOT_FOUND, "No tournament " + tournamentId));
        Tournament.Admission admission = tournament.enter(entrant, now);
        tournaments.entered(tournament, admission.entry(), now);
        events.entriesChanged(tournament, admission.changes(), now);
        entryLists.replace(tournament);
        EntryChange own = admission.changes().getFirst();
        return new EntryOutcome(entrant.playerId(), entrant.rating(), own.status(), own.position());
    }
}
