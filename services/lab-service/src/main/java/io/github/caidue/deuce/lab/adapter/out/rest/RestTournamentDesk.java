package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.api.EntriesApi;
import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.api.TournamentsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.model.Entry;
import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.model.EntryList;
import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.model.EntryRequest;
import io.github.caidue.deuce.lab.adapter.out.rest.tournament.contract.model.TournamentAnnouncement;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** tournament-service (contracts/openapi/tournament-service.yaml): entry lists (ADR 0017). */
@ApplicationScoped
class RestTournamentDesk implements TournamentDesk {

    private final TournamentsApi tournaments;
    private final EntriesApi entries;

    RestTournamentDesk(@RestClient TournamentsApi tournaments, @RestClient EntriesApi entries) {
        this.tournaments = tournaments;
        this.entries = entries;
    }

    @Override
    public UUID announce(String name, Instant startsAt, int drawSize, Instant entriesCloseAt) {
        return tournaments.createTournament(new TournamentAnnouncement().name(name)
                .startsAt(startsAt.atOffset(ZoneOffset.UTC)).drawSize(drawSize)
                .entriesCloseAt(entriesCloseAt.atOffset(ZoneOffset.UTC))).getId();
    }

    @Override
    public EntryAnswer enter(UUID tournamentId, String playerId) {
        try {
            Entry entry = entries.enterTournament(tournamentId, new EntryRequest().playerId(playerId));
            return new EntryAnswer(entry.getStatus(), entry.getPosition());
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() >= 500) {
                throw e;
            }
            return new EntryAnswer("REFUSED_" + e.getResponse().getStatus(), null);
        }
    }

    @Override
    public void withdraw(UUID tournamentId, String playerId) {
        entries.withdrawEntry(tournamentId, playerId);
    }

    @Override
    public Board board(UUID tournamentId) {
        EntryList list = tournaments.getEntryList(tournamentId);
        return new Board(list.getTournament().getName(), list.getTournament().getDrawSize(), places(list.getDraw()),
                places(list.getWaitlist()));
    }

    private static List<Place> places(List<Entry> entries) {
        return entries == null ? List.of() : entries.stream().map(e -> new Place(e.getPlayerId(), e.getRating())).toList();
    }
}
