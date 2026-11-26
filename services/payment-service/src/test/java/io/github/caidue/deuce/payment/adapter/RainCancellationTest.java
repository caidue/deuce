package io.github.caidue.deuce.payment.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;

import io.quarkus.test.junit.QuarkusTest;
import io.smallrye.reactive.messaging.kafka.companion.KafkaCompanion;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.awaitility.Awaitility;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.Test;

/** Rain cancellation (ADR 0013): a cancelled doubles booking is refunded, once. */
@QuarkusTest
class RainCancellationTest {

    @Test
    void compensatesACancelledDoublesBooking() {
        UUID booking = UUID.randomUUID();
        ChargesApiTest.charge(booking, "ana", booking + ":ana").statusCode(200);
        ChargesApiTest.charge(booking, "ben", booking + ":ben").statusCode(200);
        String event = """
                {"bookingId":"%s","courtId":"clay-1","startsAt":"2030-06-03T08:00:00Z","playerIds":["ana","ben"],
                 "sagaType":"epic","reason":"RAINED_OUT","occurredAt":"2026-11-27T10:00:00Z"}""".formatted(booking);
        try (KafkaCompanion kafka = new KafkaCompanion(
                ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class))) {
            for (int i = 0; i < 2; i++) {   // the same event twice: compensated once
                kafka.produceStrings().fromRecords(new ProducerRecord<>("booking.events", null, booking.toString(), event,
                        List.of(new RecordHeader("id", ("cancel-" + booking).getBytes(StandardCharsets.UTF_8)),
                                new RecordHeader("eventType", "DoublesBookingCancelled.v1".getBytes(StandardCharsets.UTF_8)))))
                        .awaitCompletion();
            }
        }

        Awaitility.await().atMost(Duration.ofSeconds(20)).untilAsserted(() -> given().queryParam("bookingId", booking.toString())
                .get("/charges").then().body("status", contains("REFUNDED", "REFUNDED")));
    }
}
