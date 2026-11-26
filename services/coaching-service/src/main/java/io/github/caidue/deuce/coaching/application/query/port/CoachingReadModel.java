package io.github.caidue.deuce.coaching.application.query.port;

import io.github.caidue.deuce.coaching.application.query.view.CoachView;
import io.github.caidue.deuce.coaching.application.query.view.LessonView;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CoachingReadModel {

    List<CoachView> coaches();

    Optional<LessonView> lesson(UUID lessonId);
}
