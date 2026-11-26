package io.github.caidue.deuce.lab.application.command;

import io.github.caidue.deuce.lab.application.command.port.BoardLog;
import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.command.port.PlayerRegistry;
import io.github.caidue.deuce.lab.application.command.port.RunRepository;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import io.github.caidue.deuce.lab.application.command.port.TournamentDesk.Board;
import io.github.caidue.deuce.lab.domain.EntryListCheck;
import io.github.caidue.deuce.lab.domain.EntryListCheck.Entry;
import io.github.caidue.deuce.lab.domain.InvariantCheck;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.RunMetrics;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.jboss.logging.Logger;

/**
 * Plays a tournament run (ADR 0017, ADR 0019): sixteen fresh members with different ratings enter a draw of eight at
 * the same moment. After every answer the run reads the entry list (served from Redis) and sends it to the live stream,
 * so the UI shows the board change as stronger players push in. Then the top seed withdraws, and the run checks the
 * draw, the order and the move up.
 */
@ApplicationScoped
public class TournamentRun {

    private static final Logger LOG = Logger.getLogger(TournamentRun.class);
    static final int DRAW_SIZE = 8;

    private final RunRepository runs;
    private final PlayerRegistry players;
    private final TournamentDesk tournaments;
    private final LiveUpdates live;
    private final BoardLog boards;
    private final Clock clock;
    private final Object boardLock = new Object();

    TournamentRun(RunRepository runs, PlayerRegistry players, TournamentDesk tournaments, LiveUpdates live,
                  BoardLog boards, Clock clock) {
        this.runs = runs;
        this.players = players;
        this.tournaments = tournaments;
        this.live = live;
        this.boards = boards;
        this.clock = clock;
    }

    public void play(Run run) {
        List<String> playerIds = List.of();
        try {
            List<Integer> ratings = new ArrayList<>(IntStream.range(0, run.scenario().memberships().size())
                    .mapToObj(i -> 1100 + i * 45).toList());
            Collections.shuffle(ratings);
            playerIds = players.registerRated(run.id(), ratings);
            Map<String, Integer> rated = new LinkedHashMap<>();
            for (int i = 0; i < playerIds.size(); i++) {
                rated.put(playerIds.get(i), ratings.get(i));
            }

            Instant closes = clock.instant().plus(Duration.ofDays(14));
            var tournament = tournaments.announce("Club Cup " + run.id().toString().substring(0, 4).toUpperCase(),
                    closes.plus(Duration.ofDays(3)), DRAW_SIZE, closes);
            Instant requestedAt = clock.instant();
            run.start(tournament, requestedAt);
            runs.save(run);
            live.run(run, playerIds);
            show(run, tournaments.board(tournament), null, "OPEN");

            enterAtOnce(run, tournament, playerIds);
            Board before = tournaments.board(tournament);
            Instant finalSeen = clock.instant();

            String topSeed = before.draw().getFirst().playerId();
            tournaments.withdraw(tournament, topSeed);
            Board after = tournaments.board(tournament);
            show(run, after, topSeed, "WITHDRAWN");

            List<InvariantCheck> checks = List.of(
                    EntryListCheck.strongestInTheDraw(rated, entries(before.draw()), DRAW_SIZE),
                    EntryListCheck.rankedOnce(rated, entries(before.draw()), entries(before.waitlist())),
                    EntryListCheck.firstWaitingMovedUp(entries(before.waitlist()), entries(after.draw()),
                            entries(after.waitlist()), topSeed));
            run.finish("DRAWN", null, checks, RunMetrics.of(requestedAt, finalSeen, clock.instant(), List.of()),
                    clock.instant());
        } catch (RuntimeException e) {
            LOG.warnf(e, "Run %s aborted", run.id());
            run.abort(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(), clock.instant());
        }
        runs.save(run);
        live.run(run, playerIds);
    }

    /** Everyone clicks at the same moment; after each answer the board as it is then goes to the live stream. */
    private void enterAtOnce(Run run, UUID tournament, List<String> playerIds) {
        CountDownLatch go = new CountDownLatch(1);
        try (ExecutorService entries = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> clicks = new ArrayList<>();
            for (String player : playerIds) {
                clicks.add(entries.submit(() -> {
                    go.await();
                    TournamentDesk.EntryAnswer answer = tournaments.enter(tournament, player);
                    synchronized (boardLock) {   // one board at a time, so the stream never goes back in time
                        show(run, tournaments.board(tournament), player, answer.status());
                    }
                    return null;
                }));
            }
            go.countDown();
            for (Future<?> click : clicks) {
                click.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("An entry did not get an answer: " + e.getCause().getMessage(), e);
        }
    }

    /** To the live stream, and into the run's recording so it can be replayed (ADR 0020). */
    private void show(Run run, Board board, String playerId, String change) {
        live.board(board, playerId, change);
        boards.record(run.id(), board, playerId, change, clock.instant());
    }

    private static List<Entry> entries(List<TournamentDesk.Place> places) {
        return places.stream().map(p -> new Entry(p.playerId(), p.rating())).toList();
    }
}
