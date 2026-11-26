package io.github.caidue.deuce.booking.application.command;

import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.Share;
import java.time.Instant;
import java.util.List;

/** Result of {@link HoldDoublesUseCase}: what the orchestrator needs for the next steps. */
public record HeldDoubles(BookingId bookingId, Instant slotEndsAt, Instant holdExpiresAt, long priceCents,
                          List<Share> shares) {

    static HeldDoubles of(Booking booking) {
        return new HeldDoubles(booking.id(), booking.slot().endsAt(), booking.holdExpiresAt(), booking.priceCents(), booking.shares());
    }
}
