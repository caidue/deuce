package io.github.caidue.deuce.booking.adapter;

import static io.github.caidue.deuce.booking.adapter.BookingApiTest.hold;
import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;

import io.github.caidue.deuce.booking.TestSlots;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(HoldExpiryTest.ShortHolds.class)
class HoldExpiryTest {

    public static class ShortHolds implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("deuce.booking.hold-ttl", "PT1S");
        }
    }

    @Test
    void anExpiredHoldCannotBeConfirmedAndFreesTheSlot() {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        String booking = hold("indoor-1", ten, "ana");

        Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                given().get("/bookings/" + booking).then().body("status", equalTo("EXPIRED")));

        given().post("/bookings/" + booking + "/confirmation").then().statusCode(409)
                .body("type", equalTo("HOLD_EXPIRED"));
        hold("indoor-1", ten, "ben");
    }
}
