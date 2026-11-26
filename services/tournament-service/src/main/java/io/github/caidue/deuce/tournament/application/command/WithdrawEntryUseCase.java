package io.github.caidue.deuce.tournament.application.command;

import io.github.caidue.deuce.tournament.application.command.port.EntryLists;
import io.github.caidue.deuce.tournament.application.command.port.TournamentEventPublisher;
import io.github.caidue.deuce.tournament.application.command.port.Tournaments;
import io.github.caidue.deuce.tournament.domain.Entry;
import io.github.caidue.deuce.tournament.domain.EntryChange;
import io.github.caidue.deuce.tournament.domain.EntryRefused;
import io.github.caidue.deuce.tournament.domain.Tournament;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** A player withdraws until the tournament starts; the first on the waitlist moves into the draw (ADR 0017). */
@ApplicationScoped
public class WithdrawEntryUseCase {

    private final Tournaments tournaments;
    private final EntryLists entryLists;
    private final TournamentEventPublisher events;
    private final Clock clock;

    WithdrawEntryUseCase(Tournaments tournaments, EntryLists entryLists, TournamentEventPublisher events, Clock clock) {
        this.tournaments = tournaments;
        this.entryLists = entryLists;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public EntryOutcome handle(WithdrawEntryCommand command) {
        Instant now = clock.instant();
        Tournament tournament = tournaments.lock(command.tournamentId()).orElseThrow(() -> new EntryRefused(
                EntryRefused.Reason.TOURNAMENT_NOT_FOUND, "No tournament " + command.tournamentId()));
        Entry entry = tournament.entries().entryOf(command.playerId()).orElse(null);
        List<EntryChange> changes = tournament.withdraw(command.playerId(), now);
        tournaments.withdrew(tournament.id(), command.playerId(), now);
        events.entriesChanged(tournament, changes, now);
        entryLists.replace(tournament);
        EntryChange own = changes.getFirst();
        return new EntryOutcome(command.playerId(), entry.rating(), own.status(), own.position());
    }
}
