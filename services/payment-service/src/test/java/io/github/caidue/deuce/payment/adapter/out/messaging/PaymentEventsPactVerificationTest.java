package io.github.caidue.deuce.payment.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.payment.domain.PaymentEvent;
import io.github.caidue.deuce.payment.domain.PaymentEvent.CapturedShare;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsCompleted;
import io.github.caidue.deuce.payment.domain.PaymentEvent.PaymentsFailed;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the message contracts on payment.events (ADR 0008): every event a consumer expects from
 * payment-service, produced by the real outbox mapping as Debezium publishes it.
 */
@QuarkusTest
@Provider("payment-service-events")
@PactFolder("../../contracts/pacts")
class PaymentEventsPactVerificationTest {

    private static final List<CapturedShare> CHARGES = List.of("ana", "ben", "carla", "dan").stream()
            .map(player -> new CapturedShare(UUID.randomUUID(), player, 600)).toList();

    @Inject
    OutboxPaymentEventPublisher publisher;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a PaymentsCompleted event of the Anthology saga")
    MessageAndMetadata completed() {
        return message(new PaymentsCompleted(UUID.randomUUID(), "anthology", CHARGES, Instant.now()));
    }

    @PactVerifyProvider("a PaymentsFailed event of the Anthology saga")
    MessageAndMetadata failed() {
        return message(new PaymentsFailed(UUID.randomUUID(), "anthology", "carla", Instant.now()));
    }

    @PactVerifyProvider("a PaymentsCompleted event of the Parallel saga")
    MessageAndMetadata completedParallel() {
        return message(new PaymentsCompleted(UUID.randomUUID(), "parallel", CHARGES, Instant.now()));
    }

    @PactVerifyProvider("a PaymentsFailed event of the Parallel saga")
    MessageAndMetadata failedParallel() {
        return message(new PaymentsFailed(UUID.randomUUID(), "parallel", "carla", Instant.now()));
    }

    private MessageAndMetadata message(PaymentEvent event) {
        PaymentOutboxEvent row = publisher.toOutboxEvent(event);
        return new MessageAndMetadata(row.getPayload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
