package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.LessonRunner;
import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Starts the cancellation saga again for lessons cancelled a while ago whose money has not gone back (ADR 0021): the
 * service may have stopped between accepting a cancellation and starting its workflow. Starting a running or finished
 * workflow again changes nothing, so this is safe to run any time.
 */
@ApplicationScoped
public class ResumeCancellationsUseCase {

    static final Duration GRACE = Duration.ofSeconds(30);

    private final Lessons lessons;
    private final LessonRunner runner;
    private final Clock clock;

    ResumeCancellationsUseCase(Lessons lessons, LessonRunner runner, Clock clock) {
        this.lessons = lessons;
        this.runner = runner;
        this.clock = clock;
    }

    @Transactional
    public int handle(ResumeCancellationsCommand command) {
        List<Lesson> stuck = lessons.cancelledBefore(clock.instant().minus(GRACE));
        stuck.forEach(lesson -> runner.startCancellation(
                new CancellationRequest(lesson.id(), lesson.bookingId(), lesson.refundCents(),
                    lesson.payoutsToTakeBack())));
        return stuck.size();
    }
}
