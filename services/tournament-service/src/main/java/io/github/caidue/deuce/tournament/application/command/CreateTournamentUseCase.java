package io.github.caidue.deuce.tournament.application.command;

import io.github.caidue.deuce.tournament.application.command.port.EntryLists;
import io.github.caidue.deuce.tournament.application.command.port.Tournaments;
import io.github.caidue.deuce.tournament.domain.Tournament;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.util.UUID;

/** Announces a tournament with an empty entry list. */
@ApplicationScoped
public class CreateTournamentUseCase {

    private final Tournaments tournaments;
    private final EntryLists entryLists;
    private final Clock clock;

    CreateTournamentUseCase(Tournaments tournaments, EntryLists entryLists, Clock clock) {
        this.tournaments = tournaments;
        this.entryLists = entryLists;
        this.clock = clock;
    }

    @Transactional
    public Tournament handle(CreateTournamentCommand command) {
        Tournament tournament = Tournament.announce(UUID.randomUUID(), command.name(), command.startsAt(),
                command.drawSize(), command.entriesCloseAt(), clock.instant());
        tournaments.add(tournament);
        entryLists.replace(tournament);
        return tournament;
    }
}
