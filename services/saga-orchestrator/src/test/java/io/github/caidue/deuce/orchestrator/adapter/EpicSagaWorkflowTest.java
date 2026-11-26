package io.github.caidue.deuce.orchestrator.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** POST /sagas/epic runs the real workflow on a Temporal dev server (Dev Services) against fake participants. */
@QuarkusTest
class EpicSagaWorkflowTest {

    private static final List<String> PLAYERS = List.of("ana", "ben", "carla", "dan");

    @AfterEach
    void reset() {
        FakeParticipants.DECLINED_PLAYERS.clear();
        FakeParticipants.FAIL_NEXT_QUOTA_CALL.set(false);
    }

    private static io.restassured.response.ValidatableResponse runEpic(UUID booking) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "courtId", "clay-1",
                        "startsAt", "2026-12-24T09:00:00Z", "playerIds", PLAYERS))
                .post("/sagas/epic").then();
    }

    @Test
    void confirmsWhenEveryStepSucceeds() {
        UUID booking = UUID.randomUUID();

        runEpic(booking).statusCode(200).body("status", equalTo("CONFIRMED"));

        assertThat(FakeParticipants.calls(booking)).containsExactly("hold epic", "reserve quota",
                "charge " + booking + ":ana", "charge " + booking + ":ben", "charge " + booking + ":carla",
                "charge " + booking + ":dan", "confirm");
    }

    @Test
    void compensatesWhenAShareIsDeclined() {
        FakeParticipants.DECLINED_PLAYERS.add("ben");
        UUID booking = UUID.randomUUID();

        runEpic(booking).statusCode(200).body("status", equalTo("FAILED")).body("failureReason", equalTo("PAYMENT_DECLINED"));

        assertThat(FakeParticipants.calls(booking)).endsWith("refund", "release quota", "fail PAYMENT_DECLINED");
    }

    @Test
    void startsAFairyTaleWithoutWaitingAndRunsTheSameSteps() {
        UUID booking = UUID.randomUUID();

        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "courtId", "clay-1",
                        "startsAt", "2026-12-24T09:00:00Z", "playerIds", PLAYERS))
                .post("/sagas/fairy-tale").then().statusCode(200).body("bookingId", equalTo(booking.toString()));

        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(30)).untilAsserted(() ->
                assertThat(FakeParticipants.calls(booking)).containsExactly("hold fairy-tale", "reserve quota",
                        "charge " + booking + ":ana", "charge " + booking + ":ben", "charge " + booking + ":carla",
                        "charge " + booking + ":dan", "confirm"));
    }

    @Test
    void retriesAStepThatFailsTechnically() {
        FakeParticipants.FAIL_NEXT_QUOTA_CALL.set(true);
        UUID booking = UUID.randomUUID();

        runEpic(booking).statusCode(200).body("status", equalTo("CONFIRMED"));

        assertThat(FakeParticipants.calls(booking))
                .containsSubsequence("reserve quota: connection refused", "reserve quota", "confirm");
    }

    @Test
    void aRepeatedRequestDoesNotRunTheSagaTwice() {
        UUID booking = UUID.randomUUID();
        runEpic(booking).statusCode(200);

        runEpic(booking).statusCode(200).body("status", equalTo("CONFIRMED"));

        assertThat(FakeParticipants.calls(booking).stream().filter(call -> call.startsWith("hold"))).hasSize(1);
    }
}
