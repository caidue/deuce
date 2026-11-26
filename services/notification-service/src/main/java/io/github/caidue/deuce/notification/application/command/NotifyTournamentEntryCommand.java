package io.github.caidue.deuce.notification.application.command;

import io.github.caidue.deuce.notification.domain.Notification.TournamentEntry;
import java.util.UUID;

/** {@code position} is the rank in the draw or the place on the waitlist; null after a withdrawal. */
public record NotifyTournamentEntryCommand(UUID tournamentId, String tournamentName, String playerId,
                                           TournamentEntry entry, Integer position) {}
