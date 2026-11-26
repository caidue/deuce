package io.github.caidue.deuce.coaching.domain;

/** A business answer to a lesson request, not a failure. */
public final class LessonRefused extends RuntimeException {

    public enum Reason {
        COACH_NOT_FOUND,
        COACH_BOOKED,
        LESSON_NOT_FOUND,
        /** Only a settled lesson can be cancelled: its money is where it belongs, so it can go back (ADR 0021). */
        LESSON_NOT_SETTLED,
        /** The lesson has started; within 24 hours before it a cancellation costs the court fee (ADR 0022). */
        CANCELLATION_TOO_LATE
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
