package io.github.caidue.deuce.lab.adapter.out.live;

import io.github.caidue.deuce.lab.application.command.port.TournamentDesk;
import io.github.caidue.deuce.lab.application.live.BoardUpdate;
import io.github.caidue.deuce.lab.application.command.port.LiveUpdates;
import io.github.caidue.deuce.lab.application.live.FaultUpdate;
import io.github.caidue.deuce.lab.application.live.GateUpdate;
import io.github.caidue.deuce.lab.application.live.LiveEvent;
import io.github.caidue.deuce.lab.application.live.RunUpdate;
import io.github.caidue.deuce.lab.application.live.StepUpdate;
import io.github.caidue.deuce.lab.application.query.port.LiveFeed;
import io.github.caidue.deuce.lab.domain.Fault;
import io.github.caidue.deuce.lab.domain.Run;
import io.github.caidue.deuce.lab.domain.SagaStep;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

/**
 * The live stream in memory: one publisher, every SSE client subscribes. A client that falls more than the buffer
 * behind loses events (offer drops them) instead of slowing down the lab. One lab-service instance only.
 */
@ApplicationScoped
class InMemoryLiveFeed implements LiveUpdates, LiveFeed {

    private final SubmissionPublisher<LiveEvent> publisher = new SubmissionPublisher<>();
    private final Clock clock;

    InMemoryLiveFeed(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void step(SagaStep s) {
        publish(LiveEvent.step(new StepUpdate(s.stepId(), s.sagaId(), s.sagaType(), s.service(), s.step(),
                s.compensation(), s.rejected(), s.reason(), s.playerId(), s.amountCents(), s.occurredAt()),
                clock.instant()));
    }

    @Override
    public void run(Run run, List<String> playerIds) {
        publish(LiveEvent.run(new RunUpdate(run.id(), run.scenario().name(), run.sagaType(), run.status().name(),
                run.bookingId(), List.copyOf(playerIds), run.outcome(), run.failureReason(),
                run.status() == Run.Status.FINISHED ? run.invariantsHold() : null, run.error()), clock.instant()));
    }

    @Override
    public void fault(Fault fault, boolean active) {
        publish(LiveEvent.fault(new FaultUpdate(fault.link(), fault.kind().name(), fault.millis(), active),
                clock.instant()));
    }

    @Override
    public void gate(String playerId, String courtId, int status) {
        publish(LiveEvent.gate(new GateUpdate(playerId, courtId, status), clock.instant()));
    }

    @Override
    public void board(TournamentDesk.Board board, String playerId, String change) {
        publish(LiveEvent.board(new BoardUpdate(board.name(), board.drawSize(), places(board.draw()),
                places(board.waitlist()), playerId, change), clock.instant()));
    }

    private static List<BoardUpdate.Place> places(List<TournamentDesk.Place> places) {
        return places.stream().map(p -> new BoardUpdate.Place(p.playerId(), p.rating())).toList();
    }

    @Override
    public Flow.Publisher<LiveEvent> events() {
        return publisher;
    }

    private void publish(LiveEvent event) {
        publisher.offer(event, (subscriber, dropped) -> false);
    }

    @PreDestroy
    void close() {
        publisher.close();
    }
}
