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
    @ValueSource(strings = {"epic", "anthology"})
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
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(4).containsOnly(true);
        List<String> steps = recording.getList("steps", Map.class).stream()
                .map(step -> step.get("step") + (Boolean.TRUE.equals(step.get("rejected")) ? ":REJECTED" : ""))
                .toList();
        assertThat(steps).containsExactlyInAnyOrder("HOLD_SLOT", "RESERVE_QUOTA", "CHARGE_SHARE", "CHARGE_SHARE",
                "CHARGE_SHARE:REJECTED", "FAIL_BOOKING", "REFUND_SHARE", "REFUND_SHARE", "RELEASE_QUOTA");
        assertThat(recording.getInt("run.metrics.services")).isEqualTo(3);
    }
}
