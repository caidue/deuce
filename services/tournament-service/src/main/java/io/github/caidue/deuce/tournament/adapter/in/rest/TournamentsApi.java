package io.github.caidue.deuce.tournament.adapter.in.rest;

import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.EntryList;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.Tournament;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.TournamentAnnouncement;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.resources.TournamentsResource;
import io.github.caidue.deuce.tournament.application.command.CreateTournamentCommand;
import io.github.caidue.deuce.tournament.application.command.CreateTournamentUseCase;
import io.github.caidue.deuce.tournament.application.query.GetEntryListQuery;
import io.github.caidue.deuce.tournament.application.query.GetEntryListQueryHandler;
import io.github.caidue.deuce.tournament.application.query.ListTournamentsQuery;
import io.github.caidue.deuce.tournament.application.query.ListTournamentsQueryHandler;
import io.github.caidue.deuce.tournament.application.query.view.TournamentView;
import java.util.List;
import java.util.UUID;

public class TournamentsApi implements TournamentsResource {

    private final CreateTournamentUseCase createTournament;
    private final ListTournamentsQueryHandler listTournaments;
    private final GetEntryListQueryHandler getEntryList;

    TournamentsApi(CreateTournamentUseCase createTournament, ListTournamentsQueryHandler listTournaments,
                   GetEntryListQueryHandler getEntryList) {
        this.createTournament = createTournament;
        this.listTournaments = listTournaments;
        this.getEntryList = getEntryList;
    }

    @Override
    public Tournament createTournament(TournamentAnnouncement announcement) {
        if (announcement == null || announcement.getStartsAt() == null || announcement.getEntriesCloseAt() == null
                || announcement.getDrawSize() == null) {
            throw new IllegalArgumentException("name, startsAt, drawSize and entriesCloseAt are required");
        }
        var tournament = createTournament.handle(new CreateTournamentCommand(announcement.getName(),
                announcement.getStartsAt().toInstant(), announcement.getDrawSize(),
                announcement.getEntriesCloseAt().toInstant()));
        return Contract.tournament(new TournamentView(tournament.id(), tournament.name(), tournament.startsAt(),
                tournament.drawSize(), tournament.entriesCloseAt(), 0));
    }

    @Override
    public List<Tournament> listTournaments() {
        return listTournaments.handle(new ListTournamentsQuery()).stream().map(Contract::tournament).toList();
    }

    @Override
    public EntryList getEntryList(UUID tournamentId) {
        return getEntryList.handle(new GetEntryListQuery(tournamentId))
                .map(list -> new EntryList().tournament(Contract.tournament(list.tournament()))
                        .draw(list.draw().stream().map(Contract::entry).toList())
                        .waitlist(list.waitlist().stream().map(Contract::entry).toList()))
                .orElseThrow(() -> new NotFound("TOURNAMENT_NOT_FOUND", "No tournament " + tournamentId));
    }
}
