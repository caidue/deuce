package io.github.caidue.deuce.weather;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the consumer-driven contracts (ADR 0008): replays contracts/pacts/*-weather-service.json (the lab's
 * RAIN scenario, ADR 0013) against the running service.
 */
@QuarkusTest
@Provider("weather-service")
@PactFolder("../../contracts/pacts")
class WeatherPactVerificationTest {

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", RestAssured.port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }
}
