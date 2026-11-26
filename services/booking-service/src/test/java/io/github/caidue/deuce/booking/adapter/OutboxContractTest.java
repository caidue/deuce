package io.github.caidue.deuce.booking.adapter;

import static io.github.caidue.deuce.booking.adapter.BookingApiTest.hold;
import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import io.github.caidue.deuce.booking.TestSlots;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

/**
 * Producer side of the event contracts: what booking-service writes to the outbox must validate against
 * the JSON Schemas in contracts/events/booking (Pact replaces the consumer side of this in phase 2).
 */
@QuarkusTest
@TestProfile(OutboxContractTest.KeepOutboxRows.class)
class OutboxContractTest {

    public static class KeepOutboxRows implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("quarkus.debezium-outbox.remove-after-insert", "false");
        }
    }

    private static final Path CONTRACTS = Path.of("..", "..", "contracts", "events", "booking");
    private static final Map<String, String> SCHEMA_FILES = Map.of(
            "BookingHeld.v1", "booking-held.v1.json",
            "BookingConfirmed.v1", "booking-confirmed.v1.json",
            "BookingCancelled.v1", "booking-cancelled.v1.json");

    @Inject
    DataSource dataSource;

    record OutboxRow(String aggregateType, String type, String payload, String spanContext) {}

    @Test
    void lifecycleEventsMatchTheirContracts() throws Exception {
        String booking = hold("clay-2", TestSlots.at(TestSlots.freshDay(), 18), "ana");
        given().post("/bookings/" + booking + "/confirmation").then().statusCode(204);
        given().post("/bookings/" + booking + "/cancellation").then().statusCode(204);

        List<OutboxRow> rows = outboxRowsOf(booking);

        assertThat(rows).extracting(OutboxRow::type)
                .containsExactly("BookingHeld.v1", "BookingConfirmed.v1", "BookingCancelled.v1");
        for (OutboxRow row : rows) {
            assertThat(row.aggregateType()).isEqualTo("booking");
            assertThat(row.spanContext()).as("trace context for Debezium's tracing (ADR 0009)")
                    .containsPattern("traceparent=00-[0-9a-f]{32}-[0-9a-f]{16}-0[01]");
            assertThat(schemaFor(row.type()).validate(row.payload(), InputFormat.JSON))
                    .as("%s payload %s", row.type(), row.payload())
                    .isEmpty();
        }
    }

    private static Schema schemaFor(String type) throws IOException {
        String schema = Files.readString(CONTRACTS.resolve(SCHEMA_FILES.get(type)));
        return SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_7).getSchema(schema, InputFormat.JSON);
    }

    private List<OutboxRow> outboxRowsOf(String booking) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT aggregatetype, type, payload, tracingspancontext FROM outbox_event WHERE aggregateid = ? ORDER BY timestamp")) {
            statement.setString(1, booking);
            List<OutboxRow> rows = new ArrayList<>();
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    rows.add(new OutboxRow(result.getString(1), result.getString(2), result.getString(3), result.getString(4)));
                }
            }
            return rows;
        }
    }
}
