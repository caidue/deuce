package io.github.caidue.deuce.coaching.adapter;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;

import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.http.ContentType;
import jakarta.inject.Inject;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

/** LessonBooked and LessonFailed go out through the outbox exactly once per lesson (ADR 0020). */
@QuarkusTest
@TestProfile(LessonEventsTest.KeepOutboxRows.class)
class LessonEventsTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    @Inject
    FakeParticipants participants;

    @Inject
    DataSource dataSource;

    @Test
    void aBookedLessonIsAnnouncedOnceAndAFailedOneWithItsReason() throws Exception {
        String booked = book(UUID.randomUUID().toString(), 300);   // 300 h ahead: in time to cancel
        String declined = "declined-" + UUID.randomUUID();
        participants.decline(declined);
        String failed = book(declined, 301);
        Awaitility.await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
                given().get("/lessons/" + booked).then().body("status", equalTo("SETTLED")));

        assertThat(events(booked)).containsExactly("LessonBooked.v1");
        given().post("/lessons/" + booked + "/cancellation").then().statusCode(200);
        assertThat(events(booked)).containsExactly("LessonBooked.v1", "LessonCancelled.v1");
        assertThat(events(failed)).containsExactly("LessonFailed.v1");
    }

    private static String book(String player, int hoursAhead) {
        Instant hour = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(Duration.ofHours(hoursAhead));
        return given().contentType(ContentType.JSON)
                .body(Map.of("coachId", "tomas", "playerId", player, "courtId", "clay-1", "startsAt", hour.toString()))
                .post("/lessons").then().statusCode(200).extract().path("id");
    }

    /** The outbox rows of the lesson, each checked against its contract. */
    private List<String> events(String lesson) throws Exception {
        List<String> types = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT aggregatetype, type, payload FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp")) {
            select.setString(1, lesson);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    assertThat(rows.getString("aggregatetype")).isEqualTo("coaching");
                    String type = rows.getString("type");
                    String file = switch (type) {
                        case "LessonBooked.v1" -> "lesson-booked.v1.json";
                        case "LessonCancelled.v1" -> "lesson-cancelled.v1.json";
                        default -> "lesson-failed.v1.json";
                    };
                    Schema schema;
                    try (InputStream in = Files.newInputStream(Path.of("../../contracts/events/coaching/" + file))) {
                        schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7).getSchema(in, InputFormat.JSON);
                    }
                    assertThat(schema.validate(rows.getString("payload"), InputFormat.JSON)).isEmpty();
                    types.add(type);
                }
            }
        }
        return types;
    }
}
