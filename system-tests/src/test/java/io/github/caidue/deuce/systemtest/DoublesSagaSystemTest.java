package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Phase 2 "done when", extended in phase 4: every implemented saga variant passes the same failure suite against
 * the real services, and the
 * invariants of the doubles booking hold after every run (context/domain/doubles-split-payment.md):
 * no orphaned holds, no double charges, no money kept for a failed booking. Scenarios: everyone pays, a payment is
 * declined, a player may not book, the hold runs out while the players are charged.
 */
class DoublesSagaSystemTest {

    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final AtomicInteger NEXT_DAY = new AtomicInteger(20);
    private static final Duration SAGA_TIMEOUT = Duration.ofSeconds(90);

    private static DeuceStack stack;
    private static String booking;
    private static String player;
    private static String payment;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
        booking = stack.url(stack.booking);
        player = stack.url(stack.player);
        payment = stack.url(stack.payment);
    }

    @AfterEach
    void noProviderFaults() {
        given().baseUri(payment).contentType(ContentType.JSON).body(Map.of("declinedPlayers", List.of(), "delayMillis", 0))
                .put("/psp/faults").then().statusCode(204);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction", "horror-story", "parallel", "anthology"})
    void confirmsWhenEveryoneMayBookAndPays(String sagaType) {
        List<String> players = register("MEMBER", "MEMBER", "MEMBER", "MEMBER");
        Instant slot = freshSlot();

        JsonPath outcome = book(sagaType, "clay-1", slot, players);

        assertThat(outcome.getString("status")).isEqualTo("CONFIRMED");
        String id = outcome.getString("id");
        eventually(sagaType, () -> {
            assertThat(chargeStatuses(id)).containsExactly("CAPTURED", "CAPTURED", "CAPTURED", "CAPTURED");
            assertThat(quotaReserved(id)).isTrue();
            assertThat(slotStatus("clay-1", slot)).isEqualTo("BOOKED");
            assertInvariants(id);
        });
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction", "horror-story", "parallel", "anthology"})
    void refundsReleasesAndFreesTheSlotWhenAPaymentIsDeclined(String sagaType) {
        List<String> players = register("MEMBER", "MEMBER", "MEMBER", "MEMBER");
        declineCharges(players.get(2));
        Instant slot = freshSlot();

        JsonPath outcome = book(sagaType, "clay-2", slot, players);

        assertThat(outcome.getString("status")).isEqualTo("FAILED");
        assertThat(outcome.getString("failureReason")).isEqualTo("PAYMENT_DECLINED");
        String id = outcome.getString("id");
        eventually(sagaType, () -> {
            assertThat(chargeStatuses(id)).containsExactlyInAnyOrder("REFUNDED", "REFUNDED", "DECLINED");
            assertThat(quotaReserved(id)).isFalse();
            assertThat(slotStatus("clay-2", slot)).isEqualTo("FREE");
            assertInvariants(id);
        });
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction", "horror-story", "parallel", "anthology"})
    void chargesNobodyAndFreesTheSlotWhenAPlayerMayNotBook(String sagaType) {
        List<String> players = register("MEMBER", "MEMBER", "MEMBER", "NONE");
        Instant slot = freshSlot();

        JsonPath outcome = book(sagaType, "padel-1", slot, players);

        assertThat(outcome.getString("status")).isEqualTo("FAILED");
        assertThat(outcome.getString("failureReason")).isEqualTo("QUOTA_REJECTED");
        String id = outcome.getString("id");
        eventually(sagaType, () -> {
            if (sagaType.equals("parallel")) {
                // Parallel charges while the quota is checked, so a refused player costs four refunds (ADR 0012).
                assertThat(chargeStatuses(id)).containsExactly("REFUNDED", "REFUNDED", "REFUNDED", "REFUNDED");
            } else {
                assertThat(chargeStatuses(id)).isEmpty();
            }
            assertThat(quotaReserved(id)).isFalse();
            assertThat(slotStatus("padel-1", slot)).isEqualTo("FREE");
            assertInvariants(id);
        });
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction", "horror-story", "parallel", "anthology"})
    void refundsEveryoneWhenTheHoldRunsOutWhileCharging(String sagaType) {
        List<String> players = register("MEMBER", "MEMBER", "MEMBER", "MEMBER");
        Duration perCharge = DeuceStack.HOLD_TTL.dividedBy(4).plusMillis(500);
        slowProvider(perCharge);   // four charges take longer than the hold lasts
        Instant slot = freshSlot();

        JsonPath outcome = book(sagaType, "indoor-1", slot, players);

        assertThat(outcome.getString("status")).isEqualTo("FAILED");
        // Horror Story gives up after its wait (10 s here), before the hold even runs out (ADR 0012).
        assertThat(outcome.getString("failureReason"))
                .isEqualTo(sagaType.equals("horror-story") ? "TIMED_OUT" : "HOLD_EXPIRED");
        String id = outcome.getString("id");
        eventually(sagaType, () -> {
            assertThat(chargeStatuses(id)).containsExactly("REFUNDED", "REFUNDED", "REFUNDED", "REFUNDED");
            assertThat(quotaReserved(id)).isFalse();
            assertThat(slotStatus("indoor-1", slot)).isEqualTo("FREE");
            assertInvariants(id);
        });
    }

    // ---- Helpers ----------------------------------------------------------------------------------

    /**
     * Checks the state of all services after the booking reached its final status. Epic is atomic: everything is
     * consistent when the outcome is there. Anthology is eventual: participants compensate after the booking
     * failed, so we wait, and log how long the services disagreed (the inconsistency window).
     */
    private static void eventually(String sagaType, org.awaitility.core.ThrowingRunnable checks) {
        long start = System.nanoTime();
        Awaitility.await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).untilAsserted(checks);
        long windowMillis = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("%s: all checks passed %d ms after the final booking status (includes the time to query the services)%n",
                sagaType, windowMillis);
    }

    /**
     * Starts the saga and waits for its final state, the same way for both variants (by polling the booking).
     * Epic answers 504 when the saga takes longer than booking-service waits; it still finishes.
     */
    private JsonPath book(String sagaType, String court, Instant startsAt, List<String> players) {
        String id = given().baseUri(booking).contentType(ContentType.JSON).header("X-Saga-Type", sagaType)
                .body(Map.of("courtId", court, "startsAt", startsAt.toString(), "playerIds", players))
                .post("/doubles-bookings")
                .then().statusCode(org.hamcrest.Matchers.oneOf(201, 202, 409, 504))
                .extract().path("bookingId");
        Awaitility.await().atMost(SAGA_TIMEOUT).pollInterval(Duration.ofMillis(500)).until(() ->
                !"PENDING".equals(given().baseUri(booking).get("/doubles-bookings/" + id).then().extract().path("status")));
        return given().baseUri(booking).get("/doubles-bookings/" + id).then().statusCode(200).extract().jsonPath();
    }

    /** The doubles split payment invariants, checked against every service after a run. */
    private void assertInvariants(String id) {
        JsonPath state = given().baseUri(booking).get("/doubles-bookings/" + id).then().extract().jsonPath();
        List<Map<String, Object>> charges = charges(id);
        long captured = charges.stream().filter(c -> c.get("status").equals("CAPTURED")).count();
        long playersCharged = charges.stream().filter(c -> c.get("status").equals("CAPTURED"))
                .map(c -> c.get("playerId")).distinct().count();
        assertThat(captured).as("no double charges").isEqualTo(playersCharged);
        if (state.getString("status").equals("FAILED")) {
            assertThat(captured).as("no money kept for a failed booking").isZero();
            assertThat(quotaReserved(id)).as("no quota kept for a failed booking").isFalse();
            assertThat(slotStatus(state.getString("courtId"), Instant.parse(state.getString("startsAt"))))
                    .as("no orphaned hold").isEqualTo("FREE");
        } else {
            assertThat(captured).as("every share is paid").isEqualTo(4);
        }
    }

    private List<String> register(String... memberships) {
        List<String> ids = new ArrayList<>();
        for (String membership : memberships) {
            String id = membership.toLowerCase() + "-" + UUID.randomUUID();
            given().baseUri(player).contentType(ContentType.JSON).body(Map.of("name", id, "membership", membership))
                    .put("/players/" + id).then().statusCode(204);
            ids.add(id);
        }
        return ids;
    }

    private void declineCharges(String playerId) {
        given().baseUri(payment).contentType(ContentType.JSON)
                .body(Map.of("declinedPlayers", List.of(playerId), "delayMillis", 0))
                .put("/psp/faults").then().statusCode(204);
    }

    private void slowProvider(Duration perCall) {
        given().baseUri(payment).contentType(ContentType.JSON)
                .body(Map.of("declinedPlayers", List.of(), "delayMillis", perCall.toMillis()))
                .put("/psp/faults").then().statusCode(204);
    }

    private List<Map<String, Object>> charges(String bookingId) {
        return given().baseUri(payment).queryParam("bookingId", bookingId).get("/charges").then().statusCode(200)
                .extract().jsonPath().getList("$");
    }

    private List<String> chargeStatuses(String bookingId) {
        return charges(bookingId).stream().map(c -> (String) c.get("status")).toList();
    }

    private boolean quotaReserved(String bookingId) {
        return given().baseUri(player).get("/quota-reservations/" + bookingId).then().extract().statusCode() == 200;
    }

    private String slotStatus(String court, Instant startsAt) {
        LocalDate day = startsAt.atZone(CLUB).toLocalDate();
        return given().baseUri(booking).queryParam("date", day.toString()).get("/courts/" + court + "/availability")
                .then().statusCode(200).extract().jsonPath()
                .getString("slots.find { it.startsAt == '%s' }.status".formatted(startsAt));
    }

    private static Instant freshSlot() {
        return LocalDate.now(CLUB).plusDays(NEXT_DAY.getAndIncrement()).atTime(LocalTime.of(10, 0)).atZone(CLUB).toInstant();
    }
}
