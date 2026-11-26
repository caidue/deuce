package io.github.caidue.deuce.tournament.application.command;

import java.util.UUID;

public record WithdrawEntryCommand(UUID tournamentId, String playerId) {}
