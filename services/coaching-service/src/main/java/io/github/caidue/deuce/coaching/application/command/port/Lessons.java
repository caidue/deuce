package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.domain.Lesson;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface Lessons {

    void add(Lesson lesson);

    Optional<Lesson> find(UUID lessonId);

    /** Whether the coach has a lesson that has not failed at this hour. */
    boolean coachTeaches(String coachId, Instant startsAt);

    void save(Lesson lesson);
}
