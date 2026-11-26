package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Phase 5, rain (ADR 0013): weather-service announces rain, booking-service rains out the outdoor bookings, the indoor
 * court goes to the booking made first, and the rest are cancelled after the waitlist wait (5 s here). One event fans
 * out into refunds and released quota for every cancelled booking.
 */
class RainSystemTest {

    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");

    private static DeuceStack stack;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
    }

    @Test
    void movesTheFirstBookingIndoorsAndCompensatesTheRest() {
        Instant ten = LocalDate.now(CLUB).plusDays(300).atTime(LocalTime.of(10, 0)).atZone(CLUB).toInstant();
        List<String> outdoor = new ArrayList<>();
        for (String court : List.of("clay-1", "clay-2", "padel-1")) {
            outdoor.add(bookEpic(court, ten));
        }

        given().baseUri(stack.url(stack.weather)).contentType(ContentType.JSON)
                .body(Map.of("startsAt", ten.minusSeconds(3600).toString(), "endsAt", ten.plusSeconds(3600).toString()))
                .post("/weather/rain").then().statusCode(201);

        long start = System.nanoTime();
        Awaitility.await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofMillis(500)).untilAsserted(() -> {
            assertThat(booking(outdoor.get(0))).containsEntry("status", "CONFIRMED").containsEntry("courtId", "indoor-1");
            for (String cancelled : outdoor.subList(1, 3)) {
                assertThat(booking(cancelled)).containsEntry("status", "CANCELLED").containsEntry("failureReason", "RAINED_OUT");
                assertThat(chargeStatuses(cancelled)).containsOnly("REFUNDED").hasSize(4);
                assertThat(quotaReserved(cancelled)).isFalse();
            }
            assertThat(chargeStatuses(outdoor.get(0))).containsOnly("CAPTURED").hasSize(4);
            assertThat(quotaReserved(outdoor.get(0))).isTrue();
        });
        System.out.printf("rain: the club was consistent again %d ms after the rain was announced%n",
                (System.nanoTime() - start) / 1_000_000);
    }

    private static String bookEpic(String court, Instant startsAt) {
        List<String> players = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String id = "rain-" + UUID.randomUUID();
            given().baseUri(stack.url(stack.player)).contentType(ContentType.JSON)
                    .body(Map.of("name", id, "membership", "MEMBER")).put("/players/" + id).then().statusCode(204);
            players.add(id);
        }
        return given().baseUri(stack.url(stack.booking)).contentType(ContentType.JSON).header("X-Saga-Type", "epic")
                .body(Map.of("courtId", court, "startsAt", startsAt.toString(), "playerIds", players))
                .post("/doubles-bookings").then().statusCode(201).extract().path("bookingId");
    }

    private static Map<String, Object> booking(String id) {
        return given().baseUri(stack.url(stack.booking)).get("/doubles-bookings/" + id).then().statusCode(200)
                .extract().jsonPath().getMap("$");
    }

    private static List<String> chargeStatuses(String booking) {
        return given().baseUri(stack.url(stack.payment)).queryParam("bookingId", booking).get("/charges").then()
                .extract().jsonPath().getList("status");
    }

    private static boolean quotaReserved(String booking) {
        return given().baseUri(stack.url(stack.player)).get("/quota-reservations/" + booking).then().extract()
                .statusCode() == 200;
    }
}
