package io.github.caidue.deuce.coaching.domain;

import java.time.Instant;
import java.util.Objects;

/** What other services hear about a lesson (ADR 0020): it passed the pivot, or it failed before it. */
public sealed interface LessonEvent {

    Lesson lesson();

    Coach coach();

    Instant occurredAt();

    record Booked(Lesson lesson, Coach coach, Instant occurredAt) implements LessonEvent {

        public Booked {
            Objects.requireNonNull(lesson, "lesson");
            Objects.requireNonNull(coach, "coach");
        }
    }

    record Failed(Lesson lesson, Coach coach, Instant occurredAt) implements LessonEvent {

        public Failed {
            Objects.requireNonNull(lesson, "lesson");
            Objects.requireNonNull(coach, "coach");
        }
    }
}
