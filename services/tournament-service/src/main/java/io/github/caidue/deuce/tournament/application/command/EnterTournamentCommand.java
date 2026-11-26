package io.github.caidue.deuce.tournament.application.command;

import java.util.UUID;

public record EnterTournamentCommand(UUID tournamentId, String playerId) {}
