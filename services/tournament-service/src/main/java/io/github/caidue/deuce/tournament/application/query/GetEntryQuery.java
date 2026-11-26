package io.github.caidue.deuce.tournament.application.query;

import java.util.UUID;

public record GetEntryQuery(UUID tournamentId, String playerId) {}
