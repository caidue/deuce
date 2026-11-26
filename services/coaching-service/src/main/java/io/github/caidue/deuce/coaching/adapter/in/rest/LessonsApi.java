package io.github.caidue.deuce.coaching.adapter.in.rest;

import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.Lesson;
import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.LessonRequest;
import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.PayoutDue;
import io.github.caidue.deuce.coaching.adapter.in.rest.contract.resources.LessonsResource;
import io.github.caidue.deuce.coaching.application.command.BookLessonCommand;
import io.github.caidue.deuce.coaching.application.command.BookLessonUseCase;
import io.github.caidue.deuce.coaching.application.query.GetLessonQuery;
import io.github.caidue.deuce.coaching.application.query.GetLessonQueryHandler;
import io.github.caidue.deuce.coaching.application.query.view.LessonView;
import java.time.ZoneOffset;
import java.util.UUID;

public class LessonsApi implements LessonsResource {

    private final BookLessonUseCase bookLesson;
    private final GetLessonQueryHandler getLesson;

    LessonsApi(BookLessonUseCase bookLesson, GetLessonQueryHandler getLesson) {
        this.bookLesson = bookLesson;
        this.getLesson = getLesson;
    }

    @Override
    public Lesson bookLesson(LessonRequest request) {
        if (request == null || request.getStartsAt() == null || request.getCoachId() == null) {
            throw new InvalidRequest("INVALID_LESSON", "coachId, playerId, courtId and startsAt are required");
        }
        io.github.caidue.deuce.coaching.domain.Lesson lesson;
        try {
            lesson = bookLesson.handle(new BookLessonCommand(request.getCoachId(), request.getPlayerId(),
                    request.getCourtId(), request.getStartsAt().toInstant()));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequest("INVALID_LESSON", e.getMessage());
        }
        Lesson answer = new Lesson().id(lesson.id()).coachId(lesson.coachId()).playerId(lesson.playerId())
                .courtId(lesson.courtId()).startsAt(lesson.startsAt().atOffset(ZoneOffset.UTC))
                .priceCents(lesson.priceCents()).status(lesson.status().name()).bookingId(lesson.bookingId())
                .failureReason(lesson.failureReason());
        lesson.payouts().forEach(due -> answer.addPayoutsItem(new PayoutDue().payee(due.payee()).amountCents(due.amountCents())));
        return answer;
    }

    @Override
    public Lesson getLesson(UUID lessonId) {
        return getLesson.handle(new GetLessonQuery(lessonId)).map(LessonsApi::toContract)
                .orElseThrow(() -> new NotFound("LESSON_NOT_FOUND", "No lesson " + lessonId));
    }

    private static Lesson toContract(LessonView view) {
        Lesson lesson = new Lesson().id(view.id()).coachId(view.coachId()).playerId(view.playerId())
                .courtId(view.courtId()).startsAt(view.startsAt().atOffset(ZoneOffset.UTC)).priceCents(view.priceCents())
                .status(view.status()).bookingId(view.bookingId()).failureReason(view.failureReason());
        view.payouts().forEach(due -> lesson.addPayoutsItem(new PayoutDue().payee(due.payee()).amountCents(due.amountCents())));
        return lesson;
    }
}
