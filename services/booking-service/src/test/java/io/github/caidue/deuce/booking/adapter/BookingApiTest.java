package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

import io.github.caidue.deuce.booking.TestSlots;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class BookingApiTest {

    static String hold(String court, Instant startsAt, String player) {
        return given().contentType(ContentType.JSON)
                .body(Map.of("courtId", court, "startsAt", startsAt.toString(), "playerId", player))
                .post("/bookings")
                .then().statusCode(201)
                .body("holdExpiresAt", notNullValue())
                .extract().path("bookingId");
    }

    @Test
    void holdConfirmAndCancel() {
        LocalDate day = TestSlots.freshDay();
        Instant ten = TestSlots.at(day, 10);
        String booking = hold("clay-1", ten, "ana");

        given().get("/bookings/" + booking).then().statusCode(200)
                .body("status", equalTo("HELD"))
                .body("courtId", equalTo("clay-1"));
        given().post("/bookings/" + booking + "/confirmation").then().statusCode(204);
        given().get("/bookings/" + booking).then().body("status", equalTo("CONFIRMED"));

        given().post("/bookings/" + booking + "/cancellation").then().statusCode(204);
        given().get("/bookings/" + booking).then().body("status", equalTo("CANCELLED"));
        hold("clay-1", ten, "ben");
    }

    @Test
    void aClientThatChoosesTheIdGetsTheSameHoldWhenItAsksAgain() {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        String id = UUID.randomUUID().toString();
        Map<String, Object> request = Map.of("courtId", "padel-1", "startsAt", ten.toString(), "playerId", "ana",
                "bookingId", id);

        String expires = given().contentType(ContentType.JSON).body(request).post("/bookings").then().statusCode(201)
                .body("bookingId", equalTo(id)).extract().path("holdExpiresAt");
        given().post("/bookings/" + id + "/confirmation").then().statusCode(204);

        // A retry after the answer got lost, even once the booking is confirmed: the same hold, not SLOT_HELD.
        given().contentType(ContentType.JSON).body(request).post("/bookings").then().statusCode(200)
                .body("bookingId", equalTo(id)).body("holdExpiresAt", startsWith(expires.substring(0, 19)));   // stored in µs
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-2", "startsAt", ten.toString(), "playerId", "ana", "bookingId", id))
                .post("/bookings").then().statusCode(409).body("type", equalTo("INVALID_STATE"));
    }

    @Test
    void aHeldSlotCannotBeHeldAgain() {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        hold("clay-1", ten, "ana");

        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1", "startsAt", ten.toString(), "playerId", "ben"))
                .post("/bookings")
                .then().statusCode(409).contentType("application/problem+json").body("type", equalTo("SLOT_HELD"));
    }

    @Test
    void aBookedSlotCannotBeHeld() {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        given().post("/bookings/" + hold("clay-2", ten, "ana") + "/confirmation").then().statusCode(204);

        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-2", "startsAt", ten.toString(), "playerId", "ben"))
                .post("/bookings")
                .then().statusCode(409).body("type", equalTo("SLOT_BOOKED"));
    }

    @Test
    void cancellingAHoldFreesTheSlot() {
        Instant ten = TestSlots.at(TestSlots.freshDay(), 10);
        given().post("/bookings/" + hold("padel-1", ten, "ana") + "/cancellation").then().statusCode(204);

        hold("padel-1", ten, "ben");
    }

    @Test
    void rejectsInvalidSlots() {
        LocalDate day = TestSlots.freshDay();
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1", "startsAt", TestSlots.at(day, 6).toString(), "playerId", "ana"))
                .post("/bookings")
                .then().statusCode(400).body("type", equalTo("OUTSIDE_OPENING_HOURS"));
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1", "startsAt", TestSlots.at(day, 10).plusSeconds(1800).toString(),
                        "playerId", "ana"))
                .post("/bookings")
                .then().statusCode(400).body("type", equalTo("NOT_ON_FULL_HOUR"));
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "nope", "startsAt", TestSlots.at(day, 10).toString(), "playerId", "ana"))
                .post("/bookings")
                .then().statusCode(400).body("type", equalTo("UNKNOWN_COURT"));
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1", "startsAt", TestSlots.at(LocalDate.now(TestSlots.CLUB).minusDays(1), 10)
                        .toString(), "playerId", "ana"))
                .post("/bookings")
                .then().statusCode(400).body("type", equalTo("SLOT_IN_PAST"));
        given().contentType(ContentType.JSON)
                .body(Map.of("courtId", "clay-1"))
                .post("/bookings")
                .then().statusCode(400);
    }

    @Test
    void unknownBookings() {
        String unknown = "00000000-0000-0000-0000-000000000000";
        given().get("/bookings/" + unknown).then().statusCode(404);
        given().post("/bookings/" + unknown + "/confirmation").then().statusCode(404)
                .body("type", equalTo("BOOKING_NOT_FOUND"));
    }

    @Test
    void listsCourts() {
        given().get("/courts").then().statusCode(200)
                .body("id", hasItems("clay-1", "clay-2", "indoor-1", "padel-1"));
    }

    @Test
    void availabilityShowsFreeHeldAndBookedSlots() {
        LocalDate day = TestSlots.freshDay();
        hold("clay-1", TestSlots.at(day, 9), "ana");
        given().post("/bookings/" + hold("clay-1", TestSlots.at(day, 10), "ben") + "/confirmation")
                .then().statusCode(204);

        given().queryParam("date", day.toString()).get("/courts/clay-1/availability")
                .then().statusCode(200)
                .body("slots", hasSize(15))                       // 07:00 to 22:00
                .body("slots[0].startsAt", equalTo(TestSlots.at(day, 7).toString()))
                .body("slots[2].status", equalTo("HELD"))
                .body("slots[3].status", equalTo("BOOKED"))
                .body("slots[4].status", equalTo("FREE"));
        given().queryParam("date", day.toString()).get("/courts/nope/availability").then().statusCode(404);
    }
}
