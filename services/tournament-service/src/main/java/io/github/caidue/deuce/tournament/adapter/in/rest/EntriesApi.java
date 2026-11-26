package io.github.caidue.deuce.tournament.adapter.in.rest;

import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.Entry;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.EntryRequest;
import io.github.caidue.deuce.tournament.adapter.in.rest.contract.resources.EntriesResource;
import io.github.caidue.deuce.tournament.application.command.EnterTournamentCommand;
import io.github.caidue.deuce.tournament.application.command.EnterTournamentUseCase;
import io.github.caidue.deuce.tournament.application.command.WithdrawEntryCommand;
import io.github.caidue.deuce.tournament.application.command.WithdrawEntryUseCase;
import io.github.caidue.deuce.tournament.application.query.GetEntryQuery;
import io.github.caidue.deuce.tournament.application.query.GetEntryQueryHandler;
import java.util.UUID;

public class EntriesApi implements EntriesResource {

    private final EnterTournamentUseCase enterTournament;
    private final WithdrawEntryUseCase withdrawEntry;
    private final GetEntryQueryHandler getEntry;

    EntriesApi(EnterTournamentUseCase enterTournament, WithdrawEntryUseCase withdrawEntry, GetEntryQueryHandler getEntry) {
        this.enterTournament = enterTournament;
        this.withdrawEntry = withdrawEntry;
        this.getEntry = getEntry;
    }

    @Override
    public Entry enterTournament(UUID tournamentId, EntryRequest request) {
        if (request == null || request.getPlayerId() == null || request.getPlayerId().isBlank()) {
            throw new IllegalArgumentException("playerId is required");
        }
        return Contract.entry(enterTournament.handle(new EnterTournamentCommand(tournamentId, request.getPlayerId())));
    }

    @Override
    public Entry getEntry(UUID tournamentId, String playerId) {
        return getEntry.handle(new GetEntryQuery(tournamentId, playerId)).map(Contract::entry)
                .orElseThrow(() -> new NotFound("NOT_ENTERED", playerId + " has not entered " + tournamentId));
    }

    @Override
    public Entry withdrawEntry(UUID tournamentId, String playerId) {
        return Contract.entry(withdrawEntry.handle(new WithdrawEntryCommand(tournamentId, playerId)));
    }
}
