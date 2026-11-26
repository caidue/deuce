package io.github.caidue.deuce.player.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaRejected;
import io.github.caidue.deuce.player.domain.QuotaEvent.QuotaReserved;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class QuotaReservationTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
    private static final Instant SLOT_ENDS_AT = Instant.parse("2026-11-27T10:00:00Z");

    private static Map<String, Player> players(Player... players) {
        return java.util.Arrays.stream(players).collect(java.util.stream.Collectors.toMap(Player::id, p -> p));
    }

    @Test
    void reservesForAllPlayers() {
        var decision = QuotaReservation.decide(UUID.randomUUID(), List.of("a", "b"), SLOT_ENDS_AT,
                players(new Player("a", "A", Membership.MEMBER, 2), new Player("b", "B", Membership.GUEST, 0)),
                "anthology", NOW);

        assertThat(decision.reservation()).isPresent();
        assertThat(decision.events()).singleElement().isInstanceOf(QuotaReserved.class);
    }

    @Test
    void rejectsOnTheFirstPlayerWhoMayNotBook() {
        var decision = QuotaReservation.decide(UUID.randomUUID(), List.of("a", "b", "c", "d"), SLOT_ENDS_AT,
                players(new Player("a", "A", Membership.MEMBER, 3), new Player("b", "B", Membership.NONE, 0),
                        new Player("d", "D", Membership.MEMBER, 0)),
                "epic", NOW);

        assertThat(decision.reservation()).isEmpty();
        assertThat(decision.rejection()).contains(new QuotaRejection("a", QuotaRejection.Reason.QUOTA_EXCEEDED));
        assertThat(decision.events()).singleElement().isInstanceOf(QuotaRejected.class);
    }

    @Test
    void reasons() {
        assertThat(new Player("b", "B", Membership.NONE, 0).refusal()).contains(QuotaRejection.Reason.NO_MEMBERSHIP);
        assertThat(new Player("g", "G", Membership.GUEST, 1).refusal()).contains(QuotaRejection.Reason.QUOTA_EXCEEDED);
        assertThat(QuotaReservation.decide(UUID.randomUUID(), List.of("x"), SLOT_ENDS_AT, Map.of(), "epic", NOW).rejection())
                .contains(new QuotaRejection("x", QuotaRejection.Reason.UNKNOWN_PLAYER));
    }

    @Test
    void countsUntilTheBookingFailsOrIsPlayed() {
        QuotaReservation reservation = QuotaReservation.decide(UUID.randomUUID(), List.of("a"), SLOT_ENDS_AT,
                players(new Player("a", "A", Membership.MEMBER, 0)), "epic", NOW).reservation().orElseThrow();

        assertThat(reservation.counts(NOW)).isTrue();
        assertThat(reservation.counts(SLOT_ENDS_AT)).as("played").isFalse();
        reservation.release();
        assertThat(reservation.counts(NOW)).as("released").isFalse();
    }
}
