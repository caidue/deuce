package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.LessonRunner;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import jakarta.enterprise.context.ApplicationScoped;
import java.time.Clock;
import java.time.Instant;

/**
 * Books a lesson (ADR 0018): reserves the coach, starts the saga, and waits until it has passed the pivot (BOOKED)
 * or failed. If that takes longer than the wait, the lesson is answered PENDING and the saga goes on.
 */
@ApplicationScoped
public class BookLessonUseCase {

    private static final long POLL_MILLIS = 100;

    private final Reserving reserving;
    private final LessonRunner runner;
    private final LessonStore store;
    private final LessonWait wait;
    private final Clock clock;

    BookLessonUseCase(Reserving reserving, LessonRunner runner, LessonStore store, LessonWait wait, Clock clock) {
        this.reserving = reserving;
        this.runner = runner;
        this.store = store;
        this.wait = wait;
        this.clock = clock;
    }

    public Lesson handle(BookLessonCommand command) {
        Lesson lesson = reserving.reserve(command, clock.instant());
        runner.start(new LessonRequest(lesson.id(), lesson.playerId(), lesson.courtId(), lesson.startsAt(),
                lesson.priceCents(), lesson.payouts()));
        Instant deadline = clock.instant().plus(wait.duration());
        Lesson current = store.current(lesson.id());
        while (current.status() == LessonStatus.PENDING && clock.instant().isBefore(deadline)) {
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
            throw new IllegalStateException("interrupted while waiting for the lesson saga", e);
        }
    }
}
