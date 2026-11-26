package io.github.caidue.deuce.lab.adapter.out.rest;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Consumer-driven contract (ADR 0008): the RAIN scenario makes it rain over the club around the booked slot
 * (ADR 0013). Writes contracts/pacts/lab-service-weather-service.json.
 */
@QuarkusTest
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "weather-service", port = "9106", pactVersion = PactSpecVersion.V3)
class WeatherPactTest {

    private static final String FROM = "2030-06-05T07:00:00Z";
    private static final String UNTIL = "2030-06-05T09:00:00Z";

    @Inject
    RestWeather weather;

    @Pact(consumer = "lab-service")
    RequestResponsePact startRain(PactDslWithProvider builder) {
        return builder
                .uponReceiving("rain over the club for two hours")
                .method("POST").path("/weather/rain")
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody().stringValue("startsAt", FROM).stringValue("endsAt", UNTIL))
                .willRespondWith().status(201)
                .body(new PactDslJsonBody().uuid("id").stringValue("startsAt", FROM).stringValue("endsAt", UNTIL))
                .toPact();
    }

    @Test
    @PactTestFor(pactMethod = "startRain")
    void makesItRain() {
        weather.rain(Instant.parse(FROM), Instant.parse(UNTIL));
    }
}
