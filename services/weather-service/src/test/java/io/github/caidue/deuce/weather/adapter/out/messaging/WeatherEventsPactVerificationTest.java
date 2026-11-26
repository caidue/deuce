package io.github.caidue.deuce.weather.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.weather.domain.RainSpell.RainStarted;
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
 * Provider side of the message contract on weather.events (ADR 0008, ADR 0013): RainStarted as the real outbox mapping
 * produces it.
 */
@QuarkusTest
@Provider("weather-service-events")
@PactFolder("../../contracts/pacts")
class WeatherEventsPactVerificationTest {

    @Inject
    OutboxWeatherEventPublisher publisher;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a RainStarted event")
    MessageAndMetadata rainStarted() {
        WeatherOutboxEvent row = publisher.toOutboxEvent(new RainStarted(UUID.randomUUID(),
                Instant.parse("2030-07-02T07:00:00Z"), Instant.parse("2030-07-02T09:00:00Z"), Instant.now()));
        return new MessageAndMetadata(row.getPayload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
