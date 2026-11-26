package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Rush hour (ADR 0014): Sunday 10:00, ten groups of four want each of the four courts, all at the same moment, through
 * the gateway. The slot holds decide: exactly one group wins each court and its saga confirms; every other group is
 * turned away with 409 before any saga starts, so it costs nobody money or quota. And one player who keeps hammering
 * the booking button is turned back by the gateway with 429.
 */
class RushHourSystemTest {

    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final List<String> COURTS = List.of("clay-1", "clay-2", "indoor-1", "padel-1");
    private static final int GROUPS_PER_COURT = 10;

    private static DeuceStack stack;
    private static String gateway;
    private static String player;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
        gateway = stack.url(stack.gateway);
        player = stack.url(stack.player);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "anthology"})
    void everyCourtGoesToExactlyOneGroup(String sagaType) throws Exception {
        Instant sunday = sundayTen(sagaType.equals("epic") ? 20 : 21);
        List<List<String>> groups = new ArrayList<>();
        for (int i = 0; i < COURTS.size() * GROUPS_PER_COURT; i++) {
            groups.add(register(4));
        }

        CountDownLatch go = new CountDownLatch(1);
        List<Future<Attempt>> futures = new ArrayList<>();
        long start = System.nanoTime();
        try (ExecutorService rush = Executors.newFixedThreadPool(groups.size())) {
            for (int i = 0; i < groups.size(); i++) {
                String court = COURTS.get(i % COURTS.size());
                List<String> group = groups.get(i);
                futures.add(rush.submit(() -> {
                    go.await();
                    return attempt(sagaType, court, sunday, group);
                }));
            }
            go.countDown();
            List<Attempt> attempts = new ArrayList<>();
            for (Future<Attempt> future : futures) {
                attempts.add(future.get());
            }
            System.out.printf("rush hour %s: %d attempts answered within %d ms%n", sagaType, attempts.size(),
                    (System.nanoTime() - start) / 1_000_000);

            List<Attempt> won = attempts.stream().filter(a -> a.bookingId() != null).toList();
            assertThat(won).extracting(Attempt::court).as("one winner per court").containsExactlyInAnyOrderElementsOf(COURTS);
            assertThat(attempts.stream().filter(a -> a.bookingId() == null).map(Attempt::status))
                    .as("everyone else is turned away before a saga starts").hasSize(attempts.size() - COURTS.size())
                    .containsOnly(409);
            for (Attempt winner : won) {
                Awaitility.await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500)).until(() ->
                        "CONFIRMED".equals(given().baseUri(gateway).get("/doubles-bookings/" + winner.bookingId())
                                .then().extract().path("status")));
            }
            for (String court : COURTS) {
                assertThat(slotStatus(court, sunday)).as(court).isEqualTo("BOOKED");
            }
        }
    }

    @Test
    void turnsBackAPlayerWhoKeepsTrying() {
        List<String> group = register(4);
        Instant taken = sundayTen(22);
        List<Integer> statuses = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            statuses.add(given().baseUri(gateway).header("X-Player-Id", group.getFirst()).header("X-Saga-Type", "anthology")
                    .contentType(ContentType.JSON)
                    .body(Map.of("courtId", "clay-1", "startsAt", taken.toString(), "playerIds", group))
                    .post("/doubles-bookings").statusCode());
        }
        // The first attempt holds the court and the next four find it held; then the bucket (5 attempts) is empty.
        // It refills one attempt per second, so a slow machine may let one more through: only "some" are refused.
        assertThat(statuses.subList(0, 5)).containsExactly(202, 409, 409, 409, 409);
        assertThat(statuses.subList(5, 10)).contains(429).isSubsetOf(409, 429);
    }

    private record Attempt(String court, int status, String bookingId) {}

    private static Attempt attempt(String sagaType, String court, Instant startsAt, List<String> group) {
        Response response = given().baseUri(gateway).header("X-Player-Id", group.getFirst()).header("X-Saga-Type", sagaType)
                .contentType(ContentType.JSON)
                .body(Map.of("courtId", court, "startsAt", startsAt.toString(), "playerIds", group))
                .post("/doubles-bookings");
        boolean started = response.statusCode() == 201 || response.statusCode() == 202 || response.statusCode() == 504;
        return new Attempt(court, response.statusCode(), started ? response.jsonPath().getString("bookingId") : null);
    }

    private static List<String> register(int count) {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String id = "rush-" + UUID.randomUUID();
            given().baseUri(player).contentType(ContentType.JSON).body(Map.of("name", id, "membership", "MEMBER"))
                    .put("/players/" + id).then().statusCode(204);
            ids.add(id);
        }
        return ids;
    }

    private static String slotStatus(String court, Instant startsAt) {
        LocalDate day = startsAt.atZone(CLUB).toLocalDate();
        return given().baseUri(gateway).queryParam("date", day.toString()).get("/courts/" + court + "/availability")
                .then().statusCode(200).extract().jsonPath()
                .getString("slots.find { it.startsAt == '%s' }.status".formatted(startsAt));
    }

    /** A Sunday 10:00 some weeks ahead; each test its own Sunday, away from the days the other suites book. */
    private static Instant sundayTen(int weeksAhead) {
        return LocalDate.now(CLUB).plusWeeks(weeksAhead).with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                .atTime(LocalTime.of(10, 0)).atZone(CLUB).toInstant();
    }
}
