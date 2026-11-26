package io.github.caidue.deuce.coaching.application.saga;

import java.util.UUID;

/** booking-service's answer to the hold: the booking, or why not (a problem type such as SLOT_BOOKED). */
public record CourtHold(boolean held, UUID bookingId, String rejection) {

    public static CourtHold held(UUID bookingId) {
        return new CourtHold(true, bookingId, null);
    }

    public static CourtHold rejected(String rejection) {
        return new CourtHold(false, null, rejection);
    }
}
