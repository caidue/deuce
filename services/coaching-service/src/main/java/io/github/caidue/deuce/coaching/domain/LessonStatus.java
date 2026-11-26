package io.github.caidue.deuce.coaching.domain;

public enum LessonStatus {
    /** The saga runs: coach reserved, court and payment not settled yet. */
    PENDING,
    /** The player paid (the pivot): the lesson happens, payouts are on their way. */
    BOOKED,
    /** Coach and club are paid. */
    SETTLED,
    /** A step before the pivot said no; everything before it was undone. */
    FAILED,
    /** The player cancelled a settled lesson in time (ADR 0021): the coach's hour is free, the money goes back. */
    CANCELLED,
    /** After a cancellation: the player is refunded and coach and club have given their payouts back. */
    REFUNDED
}
