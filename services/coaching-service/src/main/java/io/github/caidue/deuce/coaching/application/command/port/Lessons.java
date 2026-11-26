package io.github.caidue.deuce.coaching.application.command.port;

import io.github.caidue.deuce.coaching.domain.Lesson;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface Lessons {

    void add(Lesson lesson);

    Optional<Lesson> find(UUID lessonId);

    /** The lesson, locked until the transaction ends: two cancellations of one lesson are decided in turn. */
    Optional<Lesson> lock(UUID lessonId);

    /** Cancelled lessons whose money has not gone back yet, cancelled before {@code before} (ADR 0021). */
    List<Lesson> cancelledBefore(Instant before);

    /** Whether the coach has a lesson that has not failed at this hour. */
    boolean coachTeaches(String coachId, Instant startsAt);

    void save(Lesson lesson);
}
