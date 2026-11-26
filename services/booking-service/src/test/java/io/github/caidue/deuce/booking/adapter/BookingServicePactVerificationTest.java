package io.github.caidue.deuce.booking.adapter;

import static io.restassured.RestAssured.given;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.booking.TestSlots;
import io.github.caidue.deuce.booking.application.command.port.SagaOrchestrator;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the consumer-driven contracts (ADR 0008): replays contracts/pacts/*-booking-service.json
 * (lab-service's use of the public doubles API, coaching-service's of the singles API) against the running service. The public API is served
 * through SagaTypeRouting rather than the generated interface, so this test is what keeps it honest.
 */
@QuarkusTest
@Provider("booking-service")
@PactFolder("../../contracts/pacts")
class BookingServicePactVerificationTest {

    private static final List<String> PLAYERS = List.of("lab-pact-ana", "lab-pact-ben", "lab-pact-carla", "lab-pact-dan");

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @AfterEach
    void epicConfirmsAgain() {
        FakeSagaOrchestrator.NEXT.set(new SagaOrchestrator.Outcome("CONFIRMED", Optional.empty()));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @State("the Epic saga fails with PAYMENT_DECLINED")
    void epicFails() {
        FakeSagaOrchestrator.NEXT.set(new SagaOrchestrator.Outcome("FAILED", Optional.of("PAYMENT_DECLINED")));
    }

    @State("clay-2 at 2030-06-04T08:00:00Z is held")
    void slotHeld() {
        // A fixed holder, so the state can be set up again for another consumer's interaction.
        hold(UUID.fromString("e3c3d4e5-0000-4000-8000-0000000000ff"), "clay-2", "2030-06-04T08:00:00Z");
    }

    @State("doubles booking 3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21 failed with PAYMENT_DECLINED")
    void failedBooking() {
        UUID booking = UUID.fromString("3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21");
        hold(booking, "padel-1", "2030-06-05T08:00:00Z");
        given().contentType(ContentType.JSON).body(Map.of("reason", "PAYMENT_DECLINED"))
                .post("/internal/doubles-bookings/%s/failure".formatted(booking)).then().statusCode(200);
    }

    @State("doubles booking e3c3d4e5-0000-4000-8000-000000000001 is held")
    void heldBooking() {
        hold(UUID.fromString("e3c3d4e5-0000-4000-8000-000000000001"), "indoor-1", "2030-06-06T08:00:00Z");
    }

    @State("doubles booking e3c3d4e5-0000-4000-8000-000000000002 is held")
    void anotherHeldBooking() {
        hold(UUID.fromString("e3c3d4e5-0000-4000-8000-000000000002"), "padel-1", "2030-06-06T09:00:00Z");
    }

    @State("clay-1 at 2031-03-04T09:00:00Z is free")
    void lessonCourtFree() {
        // Nobody else books it.
    }

    @State("clay-1 at 2031-03-04T10:00:00Z is booked")
    void lessonCourtBooked() {
        // Booked once by another player; a second setup finds it booked already.
        var held = holdSingle("clay-1", "2031-03-04T10:00:00Z", 0);
        if (held.statusCode() == 201) {
            given().post("/bookings/" + held.path("bookingId") + "/confirmation").then().statusCode(204);
        }
    }

    @State("booking 7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c42 holds clay-1 at 2031-03-04T11:00:00Z for pact-learner")
    void lessonCourtHeld() {
        // The client chose the id, so setting the state up again gets the same hold (200).
        given().contentType(ContentType.JSON).body(Map.of("bookingId", "7a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c42",
                        "courtId", "clay-1", "startsAt", "2031-03-04T11:00:00Z", "playerId", "pact-learner"))
                .post("/bookings").then().statusCode(org.hamcrest.Matchers.oneOf(200, 201));
    }

    @State("a singles booking is held")
    Map<String, Object> singlesHeld() {
        return Map.of("bookingId", holdSingle("clay-1", TestSlots.at(TestSlots.freshDay(), 10).toString(), 201)
                .path("bookingId"));
    }

    @State("a singles booking is confirmed")
    Map<String, Object> singlesConfirmed() {
        String booking = holdSingle("clay-2", TestSlots.at(TestSlots.freshDay(), 10).toString(), 201).path("bookingId");
        given().post("/bookings/" + booking + "/confirmation").then().statusCode(204);
        return Map.of("bookingId", booking);
    }

    private static io.restassured.response.Response holdSingle(String court, String startsAt, int expectedStatus) {
        var response = given().contentType(ContentType.JSON)
                .body(Map.of("courtId", court, "startsAt", startsAt, "playerId", "pact-other"))
                .post("/bookings");
        if (expectedStatus != 0) {
            response.then().statusCode(expectedStatus);
        }
        return response;
    }

    /** The participant API is idempotent per booking id, so a state can be set up again. */
    private static void hold(UUID booking, String court, String startsAt) {
        given().contentType(ContentType.JSON)
                .body(Map.of("bookingId", booking.toString(), "sagaType", "epic", "courtId", court,
                        "startsAt", startsAt, "playerIds", PLAYERS))
                .post("/internal/doubles-bookings").then().statusCode(200);
    }
}
