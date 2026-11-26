package io.github.caidue.deuce.coaching.domain;

import java.time.Instant;
import java.util.Objects;

/** What other services hear about a lesson (ADR 0020, ADR 0021): it passed the pivot, failed before it, or was cancelled. */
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

    /** The player cancelled a settled lesson in time (ADR 0021); the money goes back. */
    record Cancelled(Lesson lesson, Coach coach, Instant occurredAt) implements LessonEvent {

        public Cancelled {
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
