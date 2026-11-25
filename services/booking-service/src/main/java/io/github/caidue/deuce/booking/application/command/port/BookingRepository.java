package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.Slot;
import java.util.Optional;

public interface BookingRepository {

    Optional<Booking> find(BookingId id);

    /** True if a confirmed booking exists for the slot. */
    boolean isBooked(Slot slot);

    /** Stores a new booking and flushes, so constraint violations surface inside the use case. */
    void add(Booking booking);

    /**
     * Stores the new state of a booking (optimistic locking on its version).
     *
     * @throws io.github.caidue.deuce.booking.domain.BookingRejectedException with {@code SLOT_BOOKED}
     *     if another booking of the same slot was confirmed first
     */
    void update(Booking booking);
}
