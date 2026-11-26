package io.github.caidue.deuce.coaching.domain;

/** A business answer to a lesson request, not a failure. */
public final class LessonRefused extends RuntimeException {

    public enum Reason {
        COACH_NOT_FOUND,
        COACH_BOOKED,
        LESSON_NOT_FOUND
    }

    private final Reason reason;

    public LessonRefused(Reason reason, String detail) {
        super(detail);
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
