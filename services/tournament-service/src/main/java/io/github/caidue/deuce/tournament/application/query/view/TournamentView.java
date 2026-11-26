package io.github.caidue.deuce.tournament.application.query.view;

import java.time.Instant;
import java.util.UUID;

/** A tournament; {@code entries} counts the players on its list (in the draw or waiting). */
public record TournamentView(UUID id, String name, Instant startsAt, int drawSize, Instant entriesCloseAt, int entries) {}
