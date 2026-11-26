package io.github.caidue.deuce.systemtest;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Phase 3: the lab plays a scenario against the real services and records the saga from the steps the
 * participants report (ADR 0011). A declined payment shows every compensation, in both saga variants.
 */
class LabRunSystemTest {

    private static DeuceStack stack;
    private static String lab;

    @BeforeAll
    static void startStack() {
        stack = DeuceStack.shared();
        lab = stack.url(stack.lab);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction", "horror-story", "parallel", "anthology"})
    void recordsADeclinedPaymentWithAllCompensations(String sagaType) {
        String run = given().baseUri(lab).contentType(ContentType.JSON)
                .body(Map.of("scenario", "PAYMENT_DECLINED", "sagaType", sagaType))
                .post("/lab/runs").then().statusCode(202).extract().path("runId");

        Awaitility.await().atMost(Duration.ofSeconds(120)).pollInterval(Duration.ofMillis(500)).until(() ->
                List.of("FINISHED", "ABORTED").contains(given().baseUri(lab).get("/lab/runs/" + run).then()
                        .extract().path("run.status")));
        JsonPath recording = given().baseUri(lab).get("/lab/runs/" + run).then().statusCode(200).extract().jsonPath();
        System.out.printf("%s: %s%n", sagaType, recording.getMap("run.metrics"));

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getString("run.outcome")).isEqualTo("FAILED");
        assertThat(recording.getString("run.failureReason")).isEqualTo("PAYMENT_DECLINED");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(5).containsOnly(true);
        List<String> steps = recording.getList("steps", Map.class).stream()
                .map(step -> step.get("step") + (Boolean.TRUE.equals(step.get("rejected")) ? ":REJECTED" : ""))
                .toList();
        assertThat(steps).containsExactlyInAnyOrder("HOLD_SLOT", "RESERVE_QUOTA", "CHARGE_SHARE", "CHARGE_SHARE",
                "CHARGE_SHARE:REJECTED", "FAIL_BOOKING", "REFUND_SHARE", "REFUND_SHARE", "RELEASE_QUOTA");
        assertThat(recording.getInt("run.metrics.services")).isEqualTo(3);
    }

    /**
     * The orchestrator cannot reach the bank for 4 s. Epic's charge fails technically, Temporal retries it (1 s, 2 s,
     * 4 s apart), and the booking is confirmed once the link is back: the first charge comes after the recorded end
     * of the fault (latency is not compared, because the cut starts before the booking request). Anthology never uses that link, so it does not
     * notice. The cut must end well before the 12 s holds of this stack: a longer one (8 s was tried) sometimes let
     * the next retry come after the hold ran out, and the booking then failed with HOLD_EXPIRED, which is correct
     * but not what this test checks.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "anthology"})
    void survivesACutLinkToTheBank(String sagaType) {
        JsonPath recording = play("BANK_UNREACHABLE", sagaType);

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getString("run.outcome")).isEqualTo("CONFIRMED");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(5).containsOnly(true);
        assertThat(recording.getList("run.faults.kind", String.class)).containsExactly("CUT");
        if (sagaType.equals("epic")) {
            java.time.Instant restored = java.time.Instant.parse(recording.getString("run.faults[0].endedAt"));
            java.time.Instant firstCharge = java.time.Instant.parse(
                    recording.getString("steps.find { it.step == 'CHARGE_SHARE' }.occurredAt"));
            assertThat(firstCharge).as("the bank was charged only once the link was back").isAfter(restored);
        }
    }

    /**
     * Rain on the confirmed booking (ADR 0013). The neighbours booked just before, so they get the indoor court; this
     * booking waits, is cancelled after booking-service's waitlist wait (5 s here), and every player is refunded.
     * The saga's own answer (confirmed) is judged only up to the rain.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "anthology"})
    void rainCancelsTheBookingAndRefundsEveryone(String sagaType) {
        JsonPath recording = play("RAIN", sagaType);

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getString("run.outcome")).isEqualTo("CANCELLED");
        assertThat(recording.getString("run.failureReason")).isEqualTo("RAINED_OUT");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(5).containsOnly(true);
        assertThat(recording.getList("run.faults.kind", String.class)).containsExactly("RAIN");
        List<String> steps = recording.getList("steps.step", String.class);
        assertThat(steps).contains("CONFIRM_BOOKING", "RAIN_OUT", "CANCEL_BOOKING", "RELEASE_QUOTA")
                .doesNotContain("MOVE_INDOORS");
        assertThat(steps.stream().filter("REFUND_SHARE"::equals)).hasSize(4);
    }

    /**
     * Rush hour through the gateway (ADR 0014): twelve groups, four courts. The run follows the first winner's saga
     * and checks that each court went to one group and every winner was confirmed. Whether a losing group is turned
     * back at the gate depends on how fast its attempts come back (Epic's are slow enough for the bucket to refill).
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"epic", "anthology"})
    void rushHourGivesEachCourtToOneGroup(String sagaType) {
        JsonPath recording = play("RUSH_HOUR", sagaType);

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getString("run.outcome")).isEqualTo("CONFIRMED");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(7).containsOnly(true);
        assertThat(recording.getString("run.invariants.find { it.name == 'each court goes to one group' }.detail"))
                .startsWith("4 groups won [clay-1, clay-2, indoor-1, padel-1]");
    }

    /**
     * Lessons (ADR 0018, ADR 0019): the lab books a lesson against the real coaching-, booking- and payment-service and
     * follows the saga from coaching-service's steps. An unreachable coach delays only the coach's payout; a declined
     * card gives the confirmed court back with nothing to refund.
     */
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"LESSON_COACH_UNREACHABLE", "LESSON_DECLINED", "LESSON_CANCELLED", "LESSON_CANCELLED_LATE"})
    void playsALesson(String scenario) {
        JsonPath recording = play(scenario, "lesson");

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).as(recording.getString("run.invariants"))
                .isNotEmpty().containsOnly(true);
        List<String> steps = recording.getList("steps.step", String.class);
        if (scenario.startsWith("LESSON_CANCELLED")) {
            assertThat(recording.getString("run.outcome")).isEqualTo("REFUNDED");
            assertThat(steps).containsSubsequence("SETTLE_LESSON", "CANCEL_LESSON", "REFUND_LESSON", "CLOSE_LESSON");
        } else if (scenario.equals("LESSON_DECLINED")) {
            assertThat(recording.getString("run.outcome")).isEqualTo("FAILED");
            assertThat(steps).containsSubsequence("CHARGE_LESSON", "CANCEL_BOOKING", "RELEASE_COACH");
        } else {
            assertThat(recording.getString("run.outcome")).isEqualTo("SETTLED");
            assertThat(steps).containsSubsequence("RESERVE_COACH", "HOLD_SLOT", "CONFIRM_BOOKING", "CHARGE_LESSON",
                    "SETTLE_LESSON").doesNotContain("CANCEL_BOOKING");
            assertThat(recording.getList("run.faults.kind", String.class)).containsExactly("UNREACHABLE");
        }
    }

    /** A tournament's entries (ADR 0017, ADR 0019): sixteen members at once, a draw of eight, one withdrawal. */
    @Test
    void playsATournamentsEntries() {
        JsonPath recording = play("TOURNAMENT_ENTRIES", "tournament");

        assertThat(recording.getString("run.status")).as(recording.getString("run.error")).isEqualTo("FINISHED");
        assertThat(recording.getString("run.outcome")).isEqualTo("DRAWN");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).as(recording.getString("run.invariants"))
                .hasSize(3).containsOnly(true);
    }

    private JsonPath play(String scenario, String sagaType) {
        String run = given().baseUri(lab).contentType(ContentType.JSON)
                .body(Map.of("scenario", scenario, "sagaType", sagaType))
                .post("/lab/runs").then().statusCode(202).extract().path("runId");
        Awaitility.await().atMost(Duration.ofSeconds(120)).pollInterval(Duration.ofMillis(500)).until(() ->
                List.of("FINISHED", "ABORTED").contains(given().baseUri(lab).get("/lab/runs/" + run).then()
                        .extract().path("run.status")));
        JsonPath recording = given().baseUri(lab).get("/lab/runs/" + run).then().statusCode(200).extract().jsonPath();
        System.out.printf("%s %s: %s%n", scenario, sagaType, recording.getMap("run.metrics"));
        return recording;
    }
}
