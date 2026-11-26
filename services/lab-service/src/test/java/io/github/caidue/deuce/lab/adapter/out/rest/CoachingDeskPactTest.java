package io.github.caidue.deuce.lab.adapter.out.rest;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008, ADR 0019): the lesson runs book a lesson and follow it. Writes
 * contracts/pacts/lab-service-coaching-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "coaching-service", port = "9109", pactVersion = PactSpecVersion.V3)
class CoachingDeskPactTest {

    private static final UUID LESSON = UUID.fromString("8c9d0e1f-2a3b-4c4d-8e5f-6a7b8c9d0e1f");
    private static final String STARTS = "2031-05-06T08:00:00Z";

    @Inject
    RestCoachingDesk coaching;

    @Pact(consumer = "lab-service")
    RequestResponsePact booksALesson(PactDslWithProvider builder) {
        return builder
                .uponReceiving("a lesson booked by the lab")
                .method("POST").path("/lessons").headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("coachId", "mila").stringValue("playerId", "lab-pact-learner")
                        .stringValue("courtId", "indoor-1").stringValue("startsAt", STARTS))
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().uuid("id", LESSON).stringMatcher("status", "PENDING|BOOKED|SETTLED|FAILED", "BOOKED")
                        .uuid("bookingId").integerType("priceCents", 6000))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact coachBusy(PactDslWithProvider builder) {
        return builder
                .given("coach mila teaches at 2031-05-06T09:00:00Z")
                .uponReceiving("a lesson at an hour the coach teaches already")
                .method("POST").path("/lessons").headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("coachId", "mila").stringValue("playerId", "lab-pact-learner")
                        .stringValue("courtId", "clay-2").stringValue("startsAt", "2031-05-06T09:00:00Z"))
                .willRespondWith().status(409).headers(Map.of("Content-Type", "application/problem+json"))
                .body(new PactDslJsonBody().stringValue("type", "COACH_BOOKED"))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact readsALesson(PactDslWithProvider builder) {
        return builder
                .given("a settled lesson")
                .uponReceiving("a request for a lesson")
                .method("GET").pathFromProviderState("/lessons/${lessonId}", "/lessons/" + LESSON)
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().valueFromProviderState("id", "lessonId", LESSON.toString())
                        .stringValue("status", "SETTLED").uuid("bookingId").integerType("priceCents", 6000))
                .toPact();
    }

    @Pact(consumer = "lab-service")
    RequestResponsePact cancelsALesson(PactDslWithProvider builder) {
        return builder
                .given("a settled lesson")
                .uponReceiving("a cancellation of a settled lesson")
                .method("POST").pathFromProviderState("/lessons/${lessonId}/cancellation", "/lessons/" + LESSON + "/cancellation")
                .willRespondWith().status(200)
                .body(new PactDslJsonBody().valueFromProviderState("id", "lessonId", LESSON.toString())
                        .stringMatcher("status", "CANCELLED|REFUNDED", "REFUNDED").integerType("priceCents", 6000)
                        .integerType("cancellationFeeCents", 0))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "cancelsALesson")
    void cancelsALesson() {
        assertThat(coaching.cancel(LESSON).status()).isEqualTo("REFUNDED");
    }

    @Test
    @PactTestFor(pactMethod = "booksALesson")
    void booksALesson() {
        assertThat(coaching.book("mila", "lab-pact-learner", "indoor-1", Instant.parse(STARTS)))
                .hasValueSatisfying(lesson -> assertThat(lesson.id()).isEqualTo(LESSON));
    }

    @Test
    @PactTestFor(pactMethod = "coachBusy")
    void aBusyCoachIsNoLesson() {
        assertThat(coaching.book("mila", "lab-pact-learner", "clay-2", Instant.parse("2031-05-06T09:00:00Z"))).isEmpty();
    }

    @Test
    @PactTestFor(pactMethod = "readsALesson")
    void readsALesson() {
        assertThat(coaching.lesson(LESSON)).hasValueSatisfying(lesson -> {
            assertThat(lesson.finished()).isTrue();
            assertThat(lesson.priceCents()).isEqualTo(6000);
        });
    }
}
