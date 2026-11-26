package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RushTest {

    private static final List<String> COURTS = List.of("clay-1", "clay-2");
    private static final Instant T0 = Instant.parse("2026-11-29T09:00:00Z");

    private static Rush.Attempt attempt(String player, String court, int status, long millis) {
        return new Rush.Attempt(player, court, status, status == 202 ? UUID.randomUUID() : null,
                T0.plusMillis(millis - 5), T0.plusMillis(millis));
    }

    @Test
    void everyCourtWentToOneGroup() {
        Rush rush = new Rush(List.of(attempt("ana", "clay-2", 202, 30), attempt("ben", "clay-1", 202, 10),
                attempt("carla", "clay-1", 409, 12), attempt("carla", "clay-2", 409, 40), attempt("carla", "clay-1", 429, 50)));

        InvariantCheck check = rush.oneGroupPerCourt(COURTS);

        assertThat(check.holds()).isTrue();
        assertThat(check.detail()).isEqualTo(
                "2 groups won [clay-1, clay-2]; 2 attempts found the court taken, 1 were turned back at the gate, 0 failed");
        assertThat(rush.firstWinner()).map(Rush.Attempt::player).contains("ben");
    }

    @Test
    void aCourtWithoutAWinnerBreaksTheRule() {
        Rush rush = new Rush(List.of(attempt("ana", "clay-1", 202, 10), attempt("ben", "clay-2", 500, 20)));

        InvariantCheck check = rush.oneGroupPerCourt(COURTS);

        assertThat(check.holds()).isFalse();
        assertThat(check.detail()).endsWith("1 failed");
    }
}
