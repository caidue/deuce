package io.github.caidue.deuce.lab.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A run from request to recording, against {@link FakeClub} and the real Kafka telemetry path. */
@QuarkusTest
class LabRunTest {

    @TestHTTPResource("/lab/stream")
    URL stream;

    static String start(String scenario, String sagaType) {
        return given().contentType(ContentType.JSON).body(Map.of("scenario", scenario, "sagaType", sagaType))
                .post("/lab/runs").then().statusCode(202).extract().path("runId");
    }

    static JsonPath awaitFinished(String run) {
        Awaitility.await().atMost(Duration.ofSeconds(30)).until(() ->
                "FINISHED".equals(given().get("/lab/runs/" + run).then().extract().path("run.status")));
        return given().get("/lab/runs/" + run).then().statusCode(200).extract().jsonPath();
    }

    @ParameterizedTest(name = "{0} via {1}")
    @CsvSource({
            "EVERYONE_PAYS,     epic,      CONFIRMED, 0",
            "PAYMENT_DECLINED,  anthology, FAILED,    4",
            "NO_MEMBERSHIP,     epic,      FAILED,    1",
            "BANK_UNREACHABLE,  epic,      CONFIRMED, 0",
            "RAIN,              anthology, CANCELLED, 6",
            "RUSH_HOUR,         parallel,  CONFIRMED, 0"})
    void playsTheScenarioAndRecordsTheSaga(String scenario, String sagaType, String outcome, int compensations) {
        String run = start(scenario, sagaType);

        JsonPath recording = awaitFinished(run);

        assertThat(recording.getInt("version")).isEqualTo(1);
        assertThat(recording.getString("run.outcome")).isEqualTo(outcome);
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).isNotEmpty().containsOnly(true);
        assertThat(recording.getInt("run.metrics.compensations")).isEqualTo(compensations);
        assertThat(recording.getList("run.faults.kind", String.class)).as("the network fault, for replays")
                .isEqualTo(switch (scenario) {
                    case "BANK_UNREACHABLE" -> List.of("CUT");
                    case "RAIN" -> List.of("RAIN");
                    default -> List.of();
                });
        assertThat(recording.getList("steps.step", String.class)).startsWith("HOLD_SLOT")
                .contains(switch (outcome) {
                    case "CONFIRMED" -> "CONFIRM_BOOKING";
                    case "CANCELLED" -> "CANCEL_BOOKING";   // rain: confirmed first, cancelled after (ADR 0013)
                    default -> "FAIL_BOOKING";
                });
        if (scenario.equals("RUSH_HOUR")) {
            assertThat(recording.getList("run.invariants.name", String.class))
                    .contains("each court goes to one group", "every winner is confirmed");
        }
        given().get("/lab/sagas/" + recording.getString("run.bookingId") + "/steps").then()
                .body("size()", equalTo(recording.getList("steps").size()));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "LESSON_COACH_UNREACHABLE, SETTLED,  0",
            "LESSON_DECLINED,          FAILED,   2",
            "LESSON_CANCELLED,         REFUNDED, 4",
            "LESSON_CANCELLED_LATE,    REFUNDED, 3"})
    void playsALessonAndChecksTheMoneyTheCourtAndThePivot(String scenario, String outcome, int compensations) {
        String run = start(scenario, "lesson");

        JsonPath recording = awaitFinished(run);

        assertThat(recording.getString("run.sagaType")).isEqualTo("lesson");
        assertThat(recording.getString("run.outcome")).isEqualTo(outcome);
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).isNotEmpty().containsOnly(true);
        assertThat(recording.getList("run.invariants.name", String.class)).contains("nothing is undone after the pivot",
                "the court matches the lesson");
        assertThat(recording.getInt("run.metrics.compensations")).isEqualTo(compensations);
        assertThat(recording.getList("steps.step", String.class)).startsWith("RESERVE_COACH", "HOLD_SLOT")
                .contains(switch (outcome) {
                    case "SETTLED" -> "SETTLE_LESSON";
                    case "REFUNDED" -> "CLOSE_LESSON";
                    default -> "RELEASE_COACH";
                });
        if (scenario.equals("LESSON_CANCELLED_LATE")) {
            assertThat(recording.getList("run.invariants.name", String.class))
                    .contains("the club keeps its court fee, the rest went back", "only the coach gives the payout back");
        }
        if (scenario.equals("LESSON_CANCELLED")) {
            assertThat(recording.getList("run.invariants.name", String.class))
                    .contains("everyone got their money back", "the player is refunded before the coach pays back");
        }
        if (scenario.equals("LESSON_COACH_UNREACHABLE")) {
            assertThat(recording.getList("run.faults.kind", String.class)).containsExactly("UNREACHABLE");
            assertThat(recording.getList("run.invariants.name", String.class)).contains("the club is not held up by the coach");
        }
    }

    @Test
    void playsATournamentsEntriesAndStreamsTheBoard() throws Exception {
        List<String> lines = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> reading = HttpClient.newHttpClient().sendAsync(HttpRequest.newBuilder(
                        URI.create(stream.toString())).header("Accept", "text/event-stream").build(),
                HttpResponse.BodyHandlers.ofLines()).thenAccept(response -> response.body().forEach(lines::add));
        Thread.sleep(500);

        JsonPath recording = awaitFinished(start("TOURNAMENT_ENTRIES", "epic"));

        assertThat(recording.getString("run.sagaType")).isEqualTo("tournament");
        assertThat(recording.getString("run.outcome")).isEqualTo("DRAWN");
        assertThat(recording.getList("run.invariants.holds", Boolean.class)).hasSize(3).containsOnly(true);
        // The recording keeps every board, in order, for a replay (ADR 0020).
        assertThat(recording.getList("boards.change", String.class)).hasSize(18).startsWith("OPEN").endsWith("WITHDRAWN");
        assertThat(recording.getInt("boards[-1].draw.size()")).isEqualTo(8);
        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(lines)
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"board\"", "\"change\":\"OPEN\""))
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"board\"", "\"change\":\"WAITLISTED\""))
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"board\"", "\"change\":\"WITHDRAWN\"")));
        assertThat(lines.stream().filter(line -> line.contains("\"type\":\"board\"")).count()).isEqualTo(18);
        reading.cancel(true);
    }

    @Test
    void streamsStepsAndRunChangesLive() throws Exception {
        List<String> lines = new CopyOnWriteArrayList<>();
        HttpClient http = HttpClient.newHttpClient();
        CompletableFuture<Void> reading = http.sendAsync(HttpRequest.newBuilder(URI.create(stream.toString()))
                        .header("Accept", "text/event-stream").build(), HttpResponse.BodyHandlers.ofInputStream())
                .thenAccept(response -> {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                        reader.lines().forEach(lines::add);
                    } catch (Exception e) {
                        // the test closes the connection
                    }
                });
        Thread.sleep(500);   // subscribed before the run starts

        String run = start("PAYMENT_DECLINED", "epic");
        awaitFinished(run);

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(lines)
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"run\"", run, "\"status\":\"FINISHED\""))
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"step\"", "\"step\":\"REFUND_SHARE\"")));
        reading.cancel(true);
    }

    @Test
    void streamsNetworkFaultsLive() throws Exception {
        List<String> lines = new CopyOnWriteArrayList<>();
        CompletableFuture<Void> reading = HttpClient.newHttpClient().sendAsync(HttpRequest.newBuilder(
                        URI.create(stream.toString())).header("Accept", "text/event-stream").build(),
                HttpResponse.BodyHandlers.ofLines()).thenAccept(response -> response.body().forEach(lines::add));
        Thread.sleep(500);

        awaitFinished(start("BANK_UNREACHABLE", "epic"));

        Awaitility.await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(lines)
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"fault\"", "\"kind\":\"CUT\"", "\"active\":true"))
                .anySatisfy(line -> assertThat(line).contains("\"type\":\"fault\"", "\"active\":false")));
        reading.cancel(true);
    }

    @Test
    void comparesTheSagasFromFinishedRuns() {
        awaitFinished(start("PAYMENT_DECLINED", "parallel"));
        awaitFinished(start("PAYMENT_DECLINED", "parallel"));

        JsonPath comparison = given().get("/lab/comparison").then().statusCode(200).extract().jsonPath();
        Map<String, Object> parallel = comparison.getMap("find { it.sagaType == 'parallel' && it.scenario == 'PAYMENT_DECLINED' }");
        assertThat((Integer) parallel.get("runs")).isGreaterThanOrEqualTo(2);
        assertThat(parallel.get("failed")).isEqualTo(parallel.get("runs"));
        assertThat(parallel.get("medianCompensations")).isEqualTo(4);
        assertThat(parallel.get("brokenRuns")).isEqualTo(0);
    }

    @Test
    void rejectsUnknownScenariosAndSagaTypes() {
        given().contentType(ContentType.JSON).body(Map.of("scenario", "HAIL", "sagaType", "epic"))
                .post("/lab/runs").then().statusCode(400).body("type", equalTo("INVALID_RUN"));
        given().contentType(ContentType.JSON).body(Map.of("scenario", "EVERYONE_PAYS", "sagaType", "time-machine"))
                .post("/lab/runs").then().statusCode(400).body("type", equalTo("INVALID_RUN"));
    }
}
