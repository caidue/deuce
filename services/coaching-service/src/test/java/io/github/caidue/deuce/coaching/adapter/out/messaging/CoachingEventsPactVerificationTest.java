package io.github.caidue.deuce.coaching.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.coaching.domain.Coach;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonEvent;
import io.github.caidue.deuce.coaching.domain.LessonStatus;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the message contract on coaching.events (ADR 0008, ADR 0020): LessonBooked and LessonFailed as the
 * real outbox mapping produces them.
 */
@QuarkusTest
@Provider("coaching-service-events")
@PactFolder("../../contracts/pacts")
class CoachingEventsPactVerificationTest {

    private static final Coach MILA = new Coach("mila", "Mila", 6000, 1500);
    private static final Instant STARTS = Instant.parse("2031-05-06T08:00:00Z");

    @Inject
    OutboxLessonEventPublisher publisher;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a LessonBooked event")
    MessageAndMetadata lessonBooked() {
        Lesson lesson = Lesson.restore(UUID.randomUUID(), "mila", "pact-learner", "indoor-1", STARTS, 6000, 1500,
                LessonStatus.BOOKED, UUID.randomUUID(), null);
        return message(new LessonEvent.Booked(lesson, MILA, Instant.now()));
    }

    @PactVerifyProvider("a LessonFailed event")
    MessageAndMetadata lessonFailed() {
        Lesson lesson = Lesson.restore(UUID.randomUUID(), "mila", "pact-declined", "clay-2", STARTS, 6000, 1500,
                LessonStatus.FAILED, UUID.randomUUID(), "PAYMENT_DECLINED");
        return message(new LessonEvent.Failed(lesson, MILA, Instant.now()));
    }

    @PactVerifyProvider("a LessonCancelled event")
    MessageAndMetadata lessonCancelled() {
        Lesson lesson = Lesson.restore(UUID.randomUUID(), "mila", "pact-cancelling", "indoor-1", STARTS, 6000, 1500,
                LessonStatus.CANCELLED, UUID.randomUUID(), null);
        return message(new LessonEvent.Cancelled(lesson, MILA, Instant.now()));
    }

    private MessageAndMetadata message(LessonEvent event) {
        CoachingOutboxEvent row = publisher.toOutboxEvent(event);
        return new MessageAndMetadata(row.getPayload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
