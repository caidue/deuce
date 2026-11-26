package io.github.caidue.deuce.player.domain;

import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaRejected;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaReserved;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One booking's claim on the quota of its players: all players or none. It counts against their quota while it is
 * {@link Status#ACTIVE} and its slot has not ended: the booking fails (compensation releases it) or is played.
 */
public final class QuotaReservation {

    public enum Status {
        ACTIVE,
        RELEASED
    }

    private final UUID bookingId;
    private final List<String> playerIds;
    private final Instant slotEndsAt;
    private Status status;

    private QuotaReservation(UUID bookingId, List<String> playerIds, Instant slotEndsAt, Status status) {
        this.bookingId = Objects.requireNonNull(bookingId, "bookingId");
        this.playerIds = List.copyOf(playerIds);
        this.slotEndsAt = Objects.requireNonNull(slotEndsAt, "slotEndsAt");
        this.status = Objects.requireNonNull(status, "status");
    }

    public static QuotaReservation restore(UUID bookingId, List<String> playerIds, Instant slotEndsAt, Status status) {
        return new QuotaReservation(bookingId, playerIds, slotEndsAt, status);
    }

    /**
     * Decides a reservation for the booking.
     *
     * @param players the known players of the request, by id, with their open bookings at {@code now}
     * @return the reservation, or the first rejection in request order
     */
    public static Decision decide(UUID bookingId, List<String> playerIds, Instant slotEndsAt,
                                  Map<String, Player> players, String sagaType, Instant now) {
        if (playerIds.isEmpty() || new LinkedHashSet<>(playerIds).size() != playerIds.size()) {
            throw new IllegalArgumentException("players must be distinct and not empty: " + playerIds);
        }
        for (String playerId : playerIds) {
            Player player = players.get(playerId);
            Optional<QuotaRejection.Reason> refusal = player == null
                    ? Optional.of(QuotaRejection.Reason.UNKNOWN_PLAYER)
                    : player.refusal();
            if (refusal.isPresent()) {
                QuotaRejection rejection = new QuotaRejection(playerId, refusal.get());
                return new Decision(Optional.empty(), Optional.of(rejection),
                        List.of(new QuotaRejected(bookingId, sagaType, rejection, now)));
            }
        }
        QuotaReservation reservation = new QuotaReservation(bookingId, playerIds, slotEndsAt, Status.ACTIVE);
        return new Decision(Optional.of(reservation), Optional.empty(),
                List.of(new QuotaReserved(bookingId, sagaType, List.copyOf(playerIds), now)));
    }

    /** Whether the reservation takes one of each player's open bookings at the given time. */
    public boolean counts(Instant now) {
        return status == Status.ACTIVE && now.isBefore(slotEndsAt);
    }

    /** Compensation. Releasing twice is fine. */
    public void release() {
        status = Status.RELEASED;
    }

    public UUID bookingId() {
        return bookingId;
    }

    public List<String> playerIds() {
        return playerIds;
    }

    public Instant slotEndsAt() {
        return slotEndsAt;
    }

    public Status status() {
        return status;
    }

    public record Decision(Optional<QuotaReservation> reservation, Optional<QuotaRejection> rejection,
                           List<QuotaEvent> events) {

        public Decision {
            events = new ArrayList<>(events);
        }
    }
}
