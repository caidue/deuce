package io.github.caidue.deuce.tournament.application.command;

import io.github.caidue.deuce.tournament.domain.EntryStatus;
import java.util.OptionalInt;

/** Where the player stands after entering or withdrawing. */
public record EntryOutcome(String playerId, int rating, EntryStatus status, OptionalInt position) {}
