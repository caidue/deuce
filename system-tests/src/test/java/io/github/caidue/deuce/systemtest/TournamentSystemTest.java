package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Phase 5, tournaments (ADR 0017): entries open and twenty members enter a draw of eight at the same moment, through
 * the gateway. Their ratings come from player-service, the tournament's lock decides one entry at a time, and the
 * entry list ends ranked exactly by rating: the eight strongest in the draw, the rest waiting in order. A withdrawal
 * moves the first on the waitlist up, and every change reaches tournament.events through the outbox.
 */
class TournamentSystemTest {

    private static DeuceStack stack;
    private static String gateway;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
        gateway = stack.url(stack.gateway);
    }

    @Test
    void theStrongestEightAreInTheDrawWhateverOrderTheEntriesArrivedIn() throws Exception {
        Instant close = Instant.now().plus(Duration.ofDays(14));
        String cup = given().baseUri(gateway).contentType(ContentType.JSON)
                .body(Map.of("name", "Spring Cup " + UUID.randomUUID(), "startsAt", close.plus(Duration.ofDays(3)).toString(),
                        "drawSize", 8, "entriesCloseAt", close.toString()))
                .post("/tournaments").then().statusCode(200).extract().path("id");
        record Member(String id, int rating) {}
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Member member = new Member("entrant-" + UUID.randomUUID(), 900 + (i * 37) % 700);
            given().baseUri(gateway).contentType(ContentType.JSON)
                    .body(Map.of("name", member.id(), "membership", "MEMBER", "rating", member.rating()))
                    .put("/players/" + member.id()).then().statusCode(204);
            members.add(member);
        }

        List<Callable<Integer>> entries = members.stream().<Callable<Integer>>map(member -> () -> given().baseUri(gateway)
                .header("X-Player-Id", member.id()).contentType(ContentType.JSON).body(Map.of("playerId", member.id()))
                .post("/tournaments/" + cup + "/entries").then().extract().statusCode()).toList();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Future<Integer> status : pool.invokeAll(entries)) {
                assertThat(status.get()).isEqualTo(200);
            }
        }

        List<String> byRating = members.stream()
                .sorted(Comparator.comparingInt(Member::rating).reversed()).map(Member::id).toList();
        List<String> draw = given().baseUri(gateway).get("/tournaments/" + cup).then().statusCode(200)
                .extract().jsonPath().getList("draw.playerId");
        assertThat(draw).hasSize(8).containsExactlyInAnyOrderElementsOf(byRating.subList(0, 8));
        // Ties rank by entry order, which the race decided; the ratings themselves never tie at the cut here.
        assertThat(members.stream().filter(m -> draw.contains(m.id())).mapToInt(Member::rating).min().orElseThrow())
                .isGreaterThan(members.stream().filter(m -> !draw.contains(m.id())).mapToInt(Member::rating).max().orElseThrow());

        String strongest = draw.getFirst();
        String firstWaiting = given().baseUri(gateway).get("/tournaments/" + cup).then()
                .extract().jsonPath().getString("waitlist[0].playerId");
        given().baseUri(gateway).post("/tournaments/" + cup + "/entries/" + strongest + "/withdrawal").then()
                .statusCode(200);
        given().baseUri(gateway).get("/tournaments/" + cup + "/entries/" + firstWaiting).then().statusCode(200)
                .body("status", org.hamcrest.Matchers.equalTo("IN_DRAW"))
                .body("position", org.hamcrest.Matchers.equalTo(8));

        // 20 entries, any moves to the waitlist the race caused, the withdrawal and the move up: all on Kafka.
        Awaitility.await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(2)).untilAsserted(() -> {
            String events = stack.topic("tournament.events");
            assertThat(events).contains("\"playerId\":\"" + strongest + "\"").contains("WITHDRAWN")
                    .contains("\"playerId\":\"" + firstWaiting + "\"").contains("MOVED_INTO_DRAW");
            assertThat(events.lines().filter(line -> line.contains(cup) && line.contains("\"reason\":\"ENTERED\"")).count())
                    .isEqualTo(20);
        });
    }
}
