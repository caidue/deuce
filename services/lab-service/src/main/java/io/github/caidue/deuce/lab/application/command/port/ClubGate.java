package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The club's entrance for clients (the gateway, ADR 0014). Booking attempts here count against the player's limit,
 * unlike the lab's direct calls to booking-service.
 */
public interface ClubGate {

    /** One doubles booking attempt in the name of the first player. */
    Answer attempt(String sagaType, String courtId, Instant startsAt, List<String> playerIds);

    /**
     * @param status    the HTTP answer: 201 or 202 (the hold worked, the saga runs), 409 (taken), 429 (turned back)
     * @param bookingId set when a saga started, also when it failed at once (Epic finds the court taken in its workflow)
     */
    record Answer(int status, Optional<UUID> bookingId) {

        /** The group got the court: its saga runs or already confirmed. */
        public boolean won() {
            return status == 201 || status == 202 || status == 504;
        }
    }
}
