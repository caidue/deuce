package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** tournament-service (ADR 0017), as the lab uses it. */
public interface TournamentDesk {

    UUID announce(String name, Instant startsAt, int drawSize, Instant entriesCloseAt);

    /** The entry's answer: IN_DRAW or WAITLISTED with the position, or a refusal's problem type. */
    EntryAnswer enter(UUID tournamentId, String playerId);

    void withdraw(UUID tournamentId, String playerId);

    Board board(UUID tournamentId);

    record EntryAnswer(String status, Integer position) {}

    record Place(String playerId, int rating) {}

    record Board(String name, int drawSize, List<Place> draw, List<Place> waitlist) {}
}
