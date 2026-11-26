package io.github.caidue.deuce.lab.application.command.port;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** booking-service's public doubles booking API, as the lab uses it. */
public interface BookingDesk {

    /** Starts the saga. A rejection (slot taken, invalid request) starts no saga. */
    Attempt book(String sagaType, String courtId, Instant startsAt, List<String> playerIds);

    Optional<Booking> booking(UUID bookingId);

    /** FREE, HELD or BOOKED. */
    String slotStatus(String courtId, LocalDate clubDate, Instant startsAt);

    record Attempt(Optional<UUID> bookingId, String rejection) {

        public static Attempt started(UUID bookingId) {
            return new Attempt(Optional.of(bookingId), null);
        }

        public static Attempt rejected(String reason) {
            return new Attempt(Optional.empty(), reason);
        }
    }

    /** status PENDING, CONFIRMED, FAILED, or after rain RAINED_OUT or CANCELLED (ADR 0013). */
    record Booking(UUID id, String status, String failureReason, String courtId, Instant startsAt) {

        public boolean pending() {
            return "PENDING".equals(status);
        }
    }
}
