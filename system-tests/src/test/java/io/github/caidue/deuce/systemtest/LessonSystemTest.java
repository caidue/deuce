package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.oneOf;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Phase 5, coach lessons (ADR 0018), against the real services: coaching-service runs the lesson saga on Temporal,
 * booking-service holds and confirms the court, payment-service charges the player and pays coach and club. The money
 * adds up (charge = payouts), a decline gives the court and the coach's hour back without a refund, and a payout the
 * provider cannot make waits, the lesson stays booked, and it is paid once the provider reaches the coach again.
 */
class LessonSystemTest {

    private static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final AtomicInteger NEXT_DAY = new AtomicInteger(920);

    private static DeuceStack stack;
    private static String gateway;
    private static String payment;
    private static String booking;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
        gateway = stack.url(stack.gateway);
        payment = stack.url(stack.payment);
        booking = stack.url(stack.booking);
    }

    @AfterEach
    void noFaults() {
        faults(List.of(), List.of());
    }

    @Test
    void theChargeIsSplitIntoPayoutsToTheCoachAndTheClub() {
        String player = member();
        JsonPath lesson = book("mila", player, "indoor-1", freshHour());
        assertThat(lesson.getString("status")).isIn("BOOKED", "SETTLED");
        String id = lesson.getString("id");
        String bookingId = lesson.getString("bookingId");

        awaitStatus(id, "SETTLED");
        given().baseUri(booking).get("/bookings/" + bookingId).then().body("status", equalTo("CONFIRMED"))
                .body("playerId", equalTo(player));
        JsonPath charges = given().baseUri(payment).queryParam("bookingId", bookingId).get("/charges").jsonPath();
        assertThat(charges.getList("status")).containsExactly("CAPTURED");
        assertThat(charges.getLong("[0].amountCents")).isEqualTo(6000);
        JsonPath payouts = given().baseUri(payment).queryParam("reference", id).get("/payouts").jsonPath();
        assertThat(payouts.getList("payee")).containsExactlyInAnyOrder("coach:mila", "club");
        assertThat(payouts.getList("amountCents", Long.class).stream().mapToLong(Long::longValue).sum()).isEqualTo(6000);
        awaitEvent(id, "\"priceCents\":6000");   // LessonBooked through the outbox (ADR 0020)
    }

    @Test
    void aDeclinedPlayerGetsNoLessonAndTheCourtAndTheCoachAreFreeAgain() {
        String broke = member();
        Instant hour = freshHour();
        faults(List.of(broke), List.of());

        JsonPath failed = book("mila", broke, "clay-2", hour);

        assertThat(failed.getString("status")).isEqualTo("FAILED");
        assertThat(failed.getString("failureReason")).isEqualTo("PAYMENT_DECLINED");
        given().baseUri(booking).get("/bookings/" + failed.getString("bookingId")).then().body("status", equalTo("CANCELLED"));
        assertThat(given().baseUri(payment).queryParam("bookingId", failed.getString("bookingId")).get("/charges")
                .jsonPath().getList("status")).containsExactly("DECLINED");

        awaitEvent(failed.getString("id"), "\"reason\":\"PAYMENT_DECLINED\"");   // LessonFailed (ADR 0020)

        // Same coach, same court, same hour: free again for the next player.
        assertThat(book("mila", member(), "clay-2", hour).getString("status")).isIn("BOOKED", "SETTLED");
    }

    @Test
    void aPayoutThatCannotBeMadeWaitsAndTheLessonStaysBooked() {
        faults(List.of(), List.of("coach:tomas"));
        JsonPath lesson = book("tomas", member(), "indoor-1", freshHour());
        String id = lesson.getString("id");
        assertThat(lesson.getString("status")).isEqualTo("BOOKED");

        Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> assertThat(
                given().baseUri(payment).queryParam("reference", id).get("/payouts").jsonPath().getList("payee"))
                .containsExactly("club"));
        given().baseUri(gateway).get("/lessons/" + id).then().body("status", equalTo("BOOKED"));

        faults(List.of(), List.of());

        awaitStatus(id, "SETTLED");
        assertThat(given().baseUri(payment).queryParam("reference", id).get("/payouts").jsonPath().getList("payee"))
                .containsExactlyInAnyOrder("coach:tomas", "club");
    }

    /**
     * A cancellation (ADR 0021): the pivot accepts it, then everything goes back. While the bank cannot reach the
     * coach, the player is refunded and the club's payout taken back; the coach's comes once the bank gets through.
     */
    @Test
    void aCancelledLessonGivesEveryoneTheirMoneyBack() {
        String player = member();
        Instant hour = freshHour();
        JsonPath lesson = book("mila", player, "clay-1", hour);
        String id = lesson.getString("id");
        String bookingId = lesson.getString("bookingId");
        awaitStatus(id, "SETTLED");
        faults(List.of(), List.of("coach:mila"));

        String answered = given().baseUri(gateway).post("/lessons/" + id + "/cancellation").then().statusCode(200)
                .extract().path("status");

        assertThat(answered).isEqualTo("CANCELLED");   // the coach's payout is still out
        assertThat(given().baseUri(payment).queryParam("bookingId", bookingId).get("/charges").jsonPath()
                .getList("status")).containsExactly("REFUNDED");
        given().baseUri(booking).get("/bookings/" + bookingId).then().body("status", equalTo("CANCELLED"));
        faults(List.of(), List.of());
        awaitStatus(id, "REFUNDED");
        JsonPath payouts = given().baseUri(payment).queryParam("reference", id).get("/payouts").jsonPath();
        assertThat(payouts.getList("status")).containsOnly("REVERSED").hasSize(2);
        awaitEvent(id, "\"refundCents\":6000");   // LessonCancelled
        assertThat(book("mila", member(), "clay-1", hour).getString("status")).isIn("BOOKED", "SETTLED");   // free again
    }

    /** The lesson's event reached coaching.events through the outbox and Debezium. */
    private static void awaitEvent(String lesson, String expected) {
        Awaitility.await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(2)).untilAsserted(() ->
                assertThat(stack.topic("coaching.events").lines().filter(line -> line.contains(lesson)))
                        .anySatisfy(line -> assertThat(line).contains(expected)));
    }

    private static JsonPath book(String coach, String player, String court, Instant startsAt) {
        return given().baseUri(gateway).contentType(ContentType.JSON)
                .body(Map.of("coachId", coach, "playerId", player, "courtId", court, "startsAt", startsAt.toString()))
                .post("/lessons").then().statusCode(200).extract().jsonPath();
    }

    private static void awaitStatus(String lesson, String status) {
        Awaitility.await().atMost(Duration.ofSeconds(60)).untilAsserted(() -> given().baseUri(gateway)
                .get("/lessons/" + lesson).then().statusCode(200).body("status", equalTo(status)));
    }

    private static String member() {
        String id = "learner-" + UUID.randomUUID();
        given().baseUri(gateway).contentType(ContentType.JSON).body(Map.of("name", id, "membership", "MEMBER"))
                .put("/players/" + id).then().statusCode(204);
        return id;
    }

    private static void faults(List<String> declinedPlayers, List<String> unreachablePayees) {
        given().baseUri(payment).contentType(ContentType.JSON)
                .body(Map.of("declinedPlayers", declinedPlayers, "delayMillis", 0, "unreachablePayees", unreachablePayees))
                .put("/psp/faults").then().statusCode(204);
    }

    private static Instant freshHour() {
        return LocalDate.now(CLUB).plusDays(NEXT_DAY.getAndIncrement()).atTime(LocalTime.of(11, 0)).atZone(CLUB).toInstant();
    }
}
