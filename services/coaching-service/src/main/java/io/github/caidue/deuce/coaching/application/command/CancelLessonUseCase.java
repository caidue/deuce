package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.LessonRunner;
import io.github.caidue.deuce.coaching.application.saga.CancellationRequest;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Instant;

/**
 * The player cancels a lesson (ADR 0021): the pivot decides at once, then the cancellation saga gives the court back,
 * refunds the player and takes the payouts back from coach and club. The answer waits until all money went back
 * (REFUNDED), or answers CANCELLED after the wait while a payee cannot be reached yet.
 */
@ApplicationScoped
public class CancelLessonUseCase {

    private static final long POLL_MILLIS = 100;

    private final CancellationAccepting accepting;
    private final LessonRunner runner;
    private final LessonStore store;
    private final LessonWait wait;
    private final Clock clock;

    CancelLessonUseCase(CancellationAccepting accepting, LessonRunner runner, LessonStore store, LessonWait wait,
                        Clock clock) {
        this.accepting = accepting;
        this.runner = runner;
        this.store = store;
        this.wait = wait;
        this.clock = clock;
    }

    public Lesson handle(CancelLessonCommand command) {
        Lesson lesson = accepting.accept(command.lessonId(), clock.instant());
        if (lesson.status() == LessonStatus.CANCELLED) {
            runner.startCancellation(new CancellationRequest(lesson.id(), lesson.bookingId(), lesson.refundCents(),
                    lesson.payoutsToTakeBack()));
        }
        Instant deadline = clock.instant().plus(wait.duration());
        Lesson current = store.current(lesson.id());
        while (current.status() == LessonStatus.CANCELLED && clock.instant().isBefore(deadline)) {
            pause();
            current = store.current(lesson.id());
        }
        return current;
    }

    private static void pause() {
        try {
            Thread.sleep(POLL_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for the cancellation", e);
        }
    }
}
