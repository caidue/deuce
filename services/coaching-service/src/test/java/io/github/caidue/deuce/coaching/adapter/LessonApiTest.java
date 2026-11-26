package io.github.caidue.deuce.coaching.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

/** Lessons through the API (ADR 0018): the saga on a real Temporal server (Dev Services), the participants faked. */
@QuarkusTest
class LessonApiTest {

    private static final AtomicInteger NEXT_HOUR = new AtomicInteger(48);

    @Inject
    FakeParticipants participants;

    @Test
    void aBookedLessonPaysTheCoachAndTheClub() {
        String player = player();
        Instant hour = freshHour();

        String lesson = book("mila", player, "clay-1", hour).statusCode(200)
                .body("status", org.hamcrest.Matchers.oneOf("BOOKED", "SETTLED")).body("priceCents", equalTo(6000))
                .body("bookingId", notNullValue())
                .body("payouts.payee", org.hamcrest.Matchers.contains("coach:mila", "club"))
                .body("payouts.amountCents", org.hamcrest.Matchers.contains(4500, 1500))
                .extract().path("id");

        awaitStatus(lesson, "SETTLED");
        assertThat(participants.calls(player)).containsExactly("hold clay-1", "confirm", "charge 6000");
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(lesson, "RESERVE_COACH", "HOLD_SLOT", "CONFIRM_BOOKING", "CHARGE_LESSON", "PAY_OUT",
                    "PAY_OUT", "SETTLE_LESSON");
        }
        assertThat(participants.calls(lesson)).containsExactlyInAnyOrder("pay coach:mila 4500", "pay club 1500");
    }

    @Test
    void aCoachTeachesOneLessonAtATime() {
        Instant hour = freshHour();
        book("tomas", player(), "clay-1", hour).statusCode(200);

        book("tomas", player(), "clay-2", hour).statusCode(409).contentType("application/problem+json")
                .body("type", equalTo("COACH_BOOKED"));
    }

    @Test
    void aTakenCourtFailsTheLessonAndTheCoachIsFreeAgain() {
        Instant hour = freshHour();
        participants.takeCourt("padel-1", hour);

        book("mila", player(), "padel-1", hour).statusCode(200)
                .body("status", equalTo("FAILED")).body("failureReason", equalTo("SLOT_BOOKED"));

        book("mila", player(), "indoor-1", hour).statusCode(200).body("status", org.hamcrest.Matchers.oneOf("BOOKED", "SETTLED"));
    }

    @Test
    void aDeclinedChargeGivesTheConfirmedCourtBack() {
        String player = player();
        participants.decline(player);

        String lesson = book("mila", player, "clay-2", freshHour()).statusCode(200)
                .body("status", equalTo("FAILED")).body("failureReason", equalTo("PAYMENT_DECLINED")).extract().path("id");

        assertThat(participants.calls(player)).containsExactly("hold clay-2", "confirm", "charge 6000", "cancel");
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(lesson, "RESERVE_COACH", "HOLD_SLOT", "CONFIRM_BOOKING", "CHARGE_LESSON:REJECTED",
                    "CANCEL_BOOKING", "RELEASE_COACH");
        }
    }

    @Test
    void aHoldThatRanOutIsGivenBackBeforeThePlayerIsCharged() {
        String player = player();
        participants.letHoldsRunOut(player);

        book("mila", player, "clay-1", freshHour()).statusCode(200).body("failureReason", equalTo("HOLD_EXPIRED"));

        assertThat(participants.calls(player)).containsExactly("hold clay-1", "confirm", "cancel");
    }

    @Test
    void aPayoutThatCannotReachTheCoachIsRetriedUntilItIsPaid() {
        participants.unreachable("coach:away", true);
        given().contentType(ContentType.JSON).body(Map.of("name", "Away", "lessonPriceCents", 5000, "courtFeeCents", 1500))
                .put("/coaches/away").then().statusCode(204);

        String lesson = book("away", player(), "clay-1", freshHour()).statusCode(200)
                .body("status", equalTo("BOOKED")).extract().path("id");
        Awaitility.await().during(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                given().get("/lessons/" + lesson).then().body("status", equalTo("BOOKED")));
        assertThat(participants.calls(lesson)).containsExactly("pay club 1500");   // the club is not held up

        participants.unreachable("coach:away", false);

        awaitStatus(lesson, "SETTLED");
        assertThat(participants.calls(lesson)).containsExactlyInAnyOrder("pay coach:away 3500", "pay club 1500");
    }

    @Test
    void aCancelledLessonGivesEveryoneTheirMoneyBackAndFreesTheCoach() {
        String player = player();
        Instant hour = freshHour().plus(Duration.ofDays(2));
        String lesson = book("mila", player, "indoor-1", hour).statusCode(200).extract().path("id");
        awaitStatus(lesson, "SETTLED");

        given().post("/lessons/" + lesson + "/cancellation").then().statusCode(200).body("status", equalTo("REFUNDED"));

        assertThat(participants.calls(player)).endsWith("cancel", "refund 6000");
        assertThat(participants.calls(lesson)).contains("reverse coach:mila", "reverse club");
        given().post("/lessons/" + lesson + "/cancellation").then().statusCode(200).body("status", equalTo("REFUNDED"));
        book("mila", player(), "clay-2", hour).statusCode(200);   // the coach's hour is free again
        try (SagaStepsProbe steps = new SagaStepsProbe()) {
            steps.awaitExactly(lesson, "RESERVE_COACH", "HOLD_SLOT", "CONFIRM_BOOKING", "CHARGE_LESSON", "PAY_OUT",
                    "PAY_OUT", "SETTLE_LESSON", "CANCEL_LESSON", "CANCEL_BOOKING", "REFUND_LESSON", "REVERSE_PAYOUT",
                    "REVERSE_PAYOUT", "CLOSE_LESSON");
        }
    }

    @Test
    void thePlayerIsRefundedAtOnceWhileTheBankCannotReachTheCoach() {
        given().contentType(ContentType.JSON).body(Map.of("name", "Far", "lessonPriceCents", 5000, "courtFeeCents", 1500))
                .put("/coaches/far").then().statusCode(204);
        String player = player();
        String lesson = book("far", player, "clay-1", freshHour().plus(Duration.ofDays(2))).statusCode(200)
                .extract().path("id");
        awaitStatus(lesson, "SETTLED");
        participants.unreachable("coach:far", true);

        given().post("/lessons/" + lesson + "/cancellation").then().statusCode(200).body("status", equalTo("CANCELLED"));

        assertThat(participants.calls(player)).endsWith("refund 5000");
        assertThat(participants.calls(lesson)).contains("reverse club").doesNotContain("reverse coach:far");
        participants.unreachable("coach:far", false);
        awaitStatus(lesson, "REFUNDED");
        assertThat(participants.calls(lesson)).contains("reverse coach:far");
    }

    @Test
    void aLateCancellationLetsTheClubKeepItsCourtFee() {
        String player = player();
        String soon = book("mila", player, "padel-1", Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(5)))
                .statusCode(200).extract().path("id");
        awaitStatus(soon, "SETTLED");

        given().post("/lessons/" + soon + "/cancellation").then().statusCode(200)
                .body("status", equalTo("REFUNDED")).body("cancellationFeeCents", equalTo(1500));

        assertThat(participants.calls(player)).endsWith("refund 4500");
        assertThat(participants.calls(soon)).contains("reverse coach:mila").doesNotContain("reverse club");
        given().get("/lessons/" + soon).then().body("cancellationFeeCents", equalTo(1500));
    }

    @Test
    void aCancellationIsRefusedBeforeTheLessonIsSettled() {

        participants.unreachable("coach:tomas", true);
        String unsettled = book("tomas", player(), "clay-1", freshHour().plus(Duration.ofDays(2))).statusCode(200)
                .body("status", equalTo("BOOKED")).extract().path("id");
        given().post("/lessons/" + unsettled + "/cancellation").then().statusCode(409)
                .body("type", equalTo("LESSON_NOT_SETTLED"));
        participants.unreachable("coach:tomas", false);
        given().post("/lessons/" + UUID.randomUUID() + "/cancellation").then().statusCode(404);
    }

    @Test
    void answersWithProblemTypes() {
        book("nobody", player(), "clay-1", freshHour()).statusCode(404).body("type", equalTo("COACH_NOT_FOUND"));
        book("mila", player(), "clay-1", Instant.now().minus(Duration.ofHours(1)).truncatedTo(ChronoUnit.HOURS))
                .statusCode(400).body("type", equalTo("INVALID_LESSON"));
        given().get("/lessons/" + UUID.randomUUID()).then().statusCode(404).body("type", equalTo("LESSON_NOT_FOUND"));
        given().contentType(ContentType.JSON).body(Map.of("name", "X", "lessonPriceCents", 1000, "courtFeeCents", 1000))
                .put("/coaches/x").then().statusCode(400).body("type", equalTo("INVALID_COACH"));
        given().get("/coaches").then().statusCode(200).body("id", hasItem("mila"));
    }

    private static ValidatableResponse book(String coach, String player, String court, Instant startsAt) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("coachId", coach, "playerId", player, "courtId", court, "startsAt", startsAt.toString()))
                .post("/lessons").then();
    }

    private static void awaitStatus(String lesson, String status) {
        Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                given().get("/lessons/" + lesson).then().statusCode(200).body("status", equalTo(status)));
    }

    private static String player() {
        return "learner-" + UUID.randomUUID();
    }

    private static Instant freshHour() {
        return Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(NEXT_HOUR.getAndIncrement()));
    }
}
