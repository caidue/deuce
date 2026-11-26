package io.github.caidue.deuce.coaching.application.command;

import io.github.caidue.deuce.coaching.application.command.port.Coaches;
import io.github.caidue.deuce.coaching.application.command.port.Lessons;
import io.github.caidue.deuce.coaching.domain.Coach;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Instant;
import java.util.UUID;

/** Reserves the coach's hour under the coach's lock, before the saga starts. */
@ApplicationScoped
public class Reserving {

    private final Coaches coaches;
    private final Lessons lessons;

    Reserving(Coaches coaches, Lessons lessons) {
        this.coaches = coaches;
        this.lessons = lessons;
    }

    @Transactional(Transactional.TxType.REQUIRES_NEW)
    public Lesson reserve(BookLessonCommand command, Instant now) {
        Coach coach = coaches.lock(command.coachId()).orElseThrow(() -> new LessonRefused(
                LessonRefused.Reason.COACH_NOT_FOUND, "No coach " + command.coachId()));
        Lesson lesson = Lesson.request(UUID.randomUUID(), coach, command.playerId(), command.courtId(),
                command.startsAt(), now);
        if (lessons.coachTeaches(coach.id(), command.startsAt())) {
            throw new LessonRefused(LessonRefused.Reason.COACH_BOOKED,
                    coach.name() + " teaches another lesson at " + command.startsAt());
        }
        lessons.add(lesson);
        return lesson;
    }
}
