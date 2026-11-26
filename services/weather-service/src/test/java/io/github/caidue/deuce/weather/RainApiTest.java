package io.github.caidue.deuce.weather;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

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
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(RainApiTest.KeepOutboxRows.class)
class RainApiTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    @Inject
    DataSource dataSource;

    @Test
    void rainIsRecordedAndAnnouncedAsRainStarted() throws Exception {
        String rain = given().contentType(ContentType.JSON)
                .body(Map.of("startsAt", "2030-06-03T08:00:00Z", "endsAt", "2030-06-03T11:00:00Z"))
                .post("/weather/rain").then().statusCode(201).body("endsAt", equalTo("2030-06-03T11:00:00Z"))
                .extract().path("id");

        given().get("/weather/rain").then().body("id", hasItem(rain));
        Schema schema;
        try (InputStream in = Files.newInputStream(Path.of("../../contracts/events/weather/rain-started.v1.json"))) {
            schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7).getSchema(in, InputFormat.JSON);
        }
        try (Connection connection = dataSource.getConnection();
                PreparedStatement select = connection.prepareStatement(
                        "SELECT aggregatetype, type, payload FROM outbox_event WHERE aggregateid = ?")) {
            select.setString(1, rain);
            try (ResultSet rows = select.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString("aggregatetype")).isEqualTo("weather");
                assertThat(rows.getString("type")).isEqualTo("RainStarted.v1");
                assertThat(schema.validate(rows.getString("payload"), InputFormat.JSON)).isEmpty();
            }
        }
    }

    @Test
    void rainMustEndAfterItStarts() {
        given().contentType(ContentType.JSON)
                .body(Map.of("startsAt", "2030-06-03T11:00:00Z", "endsAt", "2030-06-03T08:00:00Z"))
                .post("/weather/rain").then().statusCode(400).body("type", equalTo("INVALID_RAIN"));
    }
}
