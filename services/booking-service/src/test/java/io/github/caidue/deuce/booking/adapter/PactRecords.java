package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;

import io.restassured.http.ContentType;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.header.internals.RecordHeaders;
import org.apache.kafka.common.record.TimestampType;

/** Helpers for the message pact tests: a Kafka record as Debezium writes it, and a held doubles booking. */
final class PactRecords {

    static final String INSTANT = "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z";

    private PactRecords() {}

    static ConsumerRecord<String, String> record(String topic, String content, Object eventType) {
        RecordHeaders headers = new RecordHeaders(List.of(
                new RecordHeader("id", UUID.randomUUID().toString().getBytes(StandardCharsets.UTF_8)),
                new RecordHeader("eventType", ((String) eventType).getBytes(StandardCharsets.UTF_8))));
        return new ConsumerRecord<>(topic, 0, 0, 0L, TimestampType.CREATE_TIME, 0, 0, null, content, headers,
                Optional.empty());
    }

    /** Holds a doubles booking with a known id, the way the participant API does for the orchestrated sagas. */
    static void hold(String bookingId, String sagaType, String court, String startsAt) {
        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", bookingId, "sagaType", sagaType, "courtId", court, "startsAt", startsAt,
                        "playerIds", List.of("ana", "ben", "carla", "dan")))
                .post("/internal/doubles-bookings").then().statusCode(200);
    }
}
