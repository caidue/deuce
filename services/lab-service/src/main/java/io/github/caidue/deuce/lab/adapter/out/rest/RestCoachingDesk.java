package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.coaching.contract.api.LessonsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.coaching.contract.model.LessonRequest;
import io.github.caidue.deuce.lab.application.command.port.CoachingDesk;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

/** coaching-service (contracts/openapi/coaching-service.yaml): lessons (ADR 0018). */
@ApplicationScoped
class RestCoachingDesk implements CoachingDesk {

    private final LessonsApi lessons;

    RestCoachingDesk(@RestClient LessonsApi lessons) {
        this.lessons = lessons;
    }

    @Override
    public Optional<Lesson> book(String coachId, String playerId, String courtId, Instant startsAt) {
        try {
            return Optional.of(toPort(lessons.bookLesson(new LessonRequest().coachId(coachId).playerId(playerId)
                    .courtId(courtId).startsAt(startsAt.atOffset(ZoneOffset.UTC)))));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 409) {
                return Optional.empty();   // COACH_BOOKED
            }
            throw e;
        }
    }

    @Override
    public Optional<Lesson> lesson(UUID lessonId) {
        try {
            return Optional.of(toPort(lessons.getLesson(lessonId)));
        } catch (WebApplicationException e) {
            if (e.getResponse().getStatus() == 404) {
                return Optional.empty();
            }
            throw e;
        }
    }

    @Override
    public Lesson cancel(UUID lessonId) {
        return toPort(lessons.cancelLesson(lessonId));
    }

    private static Lesson toPort(io.github.caidue.deuce.lab.adapter.out.rest.coaching.contract.model.Lesson lesson) {
        return new Lesson(lesson.getId(), lesson.getStatus(), lesson.getFailureReason(), lesson.getBookingId(),
                lesson.getPriceCents(), lesson.getCancellationFeeCents() == null ? 0 : lesson.getCancellationFeeCents());
    }
}
