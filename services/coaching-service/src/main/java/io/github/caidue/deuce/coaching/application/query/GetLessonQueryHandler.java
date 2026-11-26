package io.github.caidue.deuce.coaching.application.query;

import io.github.caidue.deuce.coaching.application.query.port.CoachingReadModel;
import io.github.caidue.deuce.coaching.application.query.view.LessonView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class GetLessonQueryHandler {

    private final CoachingReadModel readModel;

    GetLessonQueryHandler(CoachingReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<LessonView> handle(GetLessonQuery query) {
        return readModel.lesson(query.lessonId());
    }
}
