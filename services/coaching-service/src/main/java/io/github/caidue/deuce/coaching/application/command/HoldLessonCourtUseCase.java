package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.CourtDesk;
import io.github.caidue.deuce.coaching.application.saga.CourtHold;
import io.github.caidue.deuce.coaching.application.saga.LessonRequest;
import io.github.caidue.deuce.coaching.domain.Lesson;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Saga step 1: hold the court in the player's name and remember the booking. A retry after the booking was
 * remembered returns it. booking-service's singles hold takes no idempotency key, so a crash between its answer and
 * our commit leaves a hold that runs out by itself, and the retry fails the lesson (ADR 0018).
 */
@ApplicationScoped
public class HoldLessonCourtUseCase {

    private final CourtDesk courts;
    private final LessonStore store;

    HoldLessonCourtUseCase(CourtDesk courts, LessonStore store) {
        this.courts = courts;
        this.store = store;
    }

    public CourtHold handle(HoldLessonCourtCommand command) {
        LessonRequest request = command.request();
        Lesson lesson = store.current(request.lessonId());
        if (lesson.bookingId() != null) {
            return CourtHold.held(lesson.bookingId());
        }
        CourtHold hold = courts.hold(request.courtId(), request.startsAt(), request.playerId());
        if (hold.held()) {
            store.update(request.lessonId(), held -> held.courtHeld(hold.bookingId()));
        }
        return hold;
    }
}
