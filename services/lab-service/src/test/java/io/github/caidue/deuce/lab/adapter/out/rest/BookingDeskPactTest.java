package io.github.caidue.deuce.lab.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.dsl.PactDslJsonArray;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): what lab-service needs from booking-service's public doubles API, through
 * the real adapter and its generated client. The lab relies on: every started saga answers with a bookingId
 * (Anthology 202, failed Epic 409 as plain JSON), a taken slot answers problem+json and starts no saga, a booking
 * can be read back with its final status, and the availability lists slots by start time.
 * Writes contracts/pacts/lab-service-booking-service.json, which booking-service verifies.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "booking-service", port = "9101", pactVersion = PactSpecVersion.V3)
class BookingDeskPactTest {

    private static final String JSON = "application/json";
    private static final List<String> PLAYERS = List.of("lab-pact-ana", "lab-pact-ben", "lab-pact-carla", "lab-pact-dan");
    // Fixed examples in the far future, so the file is stable and the provider can replay it any day.
    private static final Instant ANTHOLOGY_SLOT = Instant.parse("2030-06-03T08:00:00Z");
    private static final Instant EPIC_SLOT = Instant.parse("2030-06-03T09:00:00Z");
    private static final Instant HELD_SLOT = Instant.parse("2030-06-04T08:00:00Z");
    private static final UUID STARTED = UUID.fromString("5b1e7a52-9a0f-4c1e-8f43-2d6b7c8e9f01");
    private static final UUID FAILED = UUID.fromString("3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21");

    @Inject
    RestBookingDesk bookings;

    private static PactDslJsonBody request(String court, Instant slot) {
        PactDslJsonBody body = new PactDslJsonBody().stringValue("courtId", court).stringValue("startsAt", slot.toString());
        PactDslJsonArray players = body.array("playerIds");
        PLAYERS.forEach(players::stringValue);
        return (PactDslJsonBody) players.closeArray();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact anthologyStarts(PactDslWithProvider builder) {
        return builder
                .uponReceiving("an Anthology doubles booking")
                .method("POST").path("/doubles-bookings")
                .headers(Map.of("X-Saga-Type", "anthology", "Content-Type", JSON))
                .body(request("clay-1", ANTHOLOGY_SLOT))
                .willRespondWith().status(202)
                .body(new PactDslJsonBody().uuid("bookingId", STARTED).stringValue("status", "PENDING"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact epicFails(PactDslWithProvider builder) {
        return builder
                .given("the Epic saga fails with PAYMENT_DECLINED")
                .uponReceiving("an Epic doubles booking whose saga fails")
                .method("POST").path("/doubles-bookings")
                .headers(Map.of("X-Saga-Type", "epic", "Content-Type", JSON))
                .body(request("clay-1", EPIC_SLOT))
                .willRespondWith().status(409)
                .headers(Map.of("Content-Type", JSON))
                .body(new PactDslJsonBody().uuid("bookingId", STARTED).stringValue("status", "FAILED")
                        .stringValue("failureReason", "PAYMENT_DECLINED"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact slotTaken(PactDslWithProvider builder) {
        return builder
                .given("clay-2 at 2030-06-04T08:00:00Z is held")
                .uponReceiving("a doubles booking for a held slot")
                .method("POST").path("/doubles-bookings")
                .headers(Map.of("X-Saga-Type", "anthology", "Content-Type", JSON))
                .body(request("clay-2", HELD_SLOT))
                .willRespondWith().status(409)
                .headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "SLOT_HELD"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact failedBooking(PactDslWithProvider builder) {
        return builder
                .given("doubles booking 3c0d9e7b-6a5f-4b21-9c8d-7e6f5a4b3c21 failed with PAYMENT_DECLINED")
                .uponReceiving("a request for a failed doubles booking")
                .method("GET").path("/doubles-bookings/" + FAILED)
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id", FAILED).stringValue("status", "FAILED")
                        .stringValue("failureReason", "PAYMENT_DECLINED").stringValue("courtId", "padel-1")
                        .stringValue("startsAt", "2030-06-05T08:00:00Z"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact availability(PactDslWithProvider builder) {
        return builder
                .uponReceiving("the availability of a court on a day")
                .method("GET").path("/courts/indoor-1/availability").query("date=2030-06-03")
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().minArrayLike("slots", 1)
                        .stringValue("startsAt", "2030-06-03T08:00:00Z").stringValue("status", "FREE").closeObject()
                        .closeArray())
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "anthologyStarts")
    void anAnthologyBookingStartsASaga() {
        assertThat(bookings.book("anthology", "clay-1", ANTHOLOGY_SLOT, PLAYERS).bookingId()).contains(STARTED);
    }

    @Test
    @PactTestFor(pactMethod = "epicFails")
    void aFailedEpicSagaStillNamesItsBooking() {
        assertThat(bookings.book("epic", "clay-1", EPIC_SLOT, PLAYERS).bookingId()).contains(STARTED);
    }

    @Test
    @PactTestFor(pactMethod = "slotTaken")
    void aTakenSlotStartsNoSaga() {
        var attempt = bookings.book("anthology", "clay-2", HELD_SLOT, PLAYERS);
        assertThat(attempt.bookingId()).isEmpty();
        assertThat(attempt.rejection()).startsWith("SLOT_HELD");
    }

    @Test
    @PactTestFor(pactMethod = "failedBooking")
    void readsTheFinalStatus() {
        assertThat(bookings.booking(FAILED)).hasValueSatisfying(booking -> {
            assertThat(booking.status()).isEqualTo("FAILED");
            assertThat(booking.failureReason()).isEqualTo("PAYMENT_DECLINED");
        });
    }

    @Test
    @PactTestFor(pactMethod = "availability")
    void findsASlotByItsStart() {
        assertThat(bookings.slotStatus("indoor-1", LocalDate.parse("2030-06-03"), Instant.parse("2030-06-03T08:00:00Z")))
                .isEqualTo("FREE");
    }
}
