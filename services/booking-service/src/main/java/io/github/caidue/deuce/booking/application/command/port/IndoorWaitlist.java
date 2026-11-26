package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.BookingId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Rained-out bookings waiting for an indoor court, one queue per start time, first booked first served (ADR 0013).
 * Shared by every booking-service instance (Redis sorted sets).
 */
public interface IndoorWaitlist {

    /** Joins the queue of the start time; {@code bookedAt} decides the place. Joining twice changes nothing. */
    void join(Instant startsAt, BookingId booking, Instant bookedAt);

    /** The first booking in the queue, without taking it out. */
    Optional<BookingId> first(Instant startsAt);

    void leave(Instant startsAt, BookingId booking);

    /** Start times that have someone waiting. */
    List<Instant> startTimes();
}
