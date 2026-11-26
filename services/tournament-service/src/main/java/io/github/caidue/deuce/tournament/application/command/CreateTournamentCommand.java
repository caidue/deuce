package io.github.caidue.deuce.tournament.application.command;

import java.time.Instant;

public record CreateTournamentCommand(String name, Instant startsAt, int drawSize, Instant entriesCloseAt) {}
