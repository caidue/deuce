package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.util.UUID;

/** Keeps every entry list a tournament run showed, in order, for its recording (ADR 0020). */
public interface BoardLog {

    void record(UUID runId, TournamentDesk.Board board, String playerId, String change, Instant at);
}
