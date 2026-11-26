package io.github.caidue.deuce.lab.adapter.out.rest;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lab.application.command.port.ClubGate;
import jakarta.enterprise.context.ApplicationScoped;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Books through the gateway (ADR 0014), so the attempt counts against the player's limit. The request is
 * booking-service's own contract (contracts/openapi/booking-service.yaml), passed through; the gateway only adds 429.
 * A plain HTTP client, because the generated client of that contract is bound to booking-service's address.
 */
@ApplicationScoped
class HttpClubGate implements ClubGate {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final URI doublesBookings;
    private final ObjectMapper json;

    HttpClubGate(@ConfigProperty(name = "deuce.lab.gateway-url") URI gateway, ObjectMapper json) {
        this.doublesBookings = gateway.resolve("/doubles-bookings");
        this.json = json;
    }

    @Override
    public Answer attempt(String sagaType, String courtId, Instant startsAt, List<String> playerIds) {
        try {
            String body = json.writeValueAsString(Map.of("courtId", courtId, "startsAt", startsAt.toString(),
                    "playerIds", playerIds));
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(doublesBookings)
                    .timeout(Duration.ofSeconds(40))
                    .header("Content-Type", "application/json").header("X-Saga-Type", sagaType)
                    .header("X-Player-Id", playerIds.getFirst())
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
            return new Answer(response.statusCode(), bookingId(response.body()));
        } catch (IOException e) {
            throw new UncheckedIOException("The gateway did not answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted", e);
        }
    }

    private Optional<UUID> bookingId(String body) {
        try {
            JsonNode id = json.readTree(body).get("bookingId");
            return id == null || id.isNull() ? Optional.empty() : Optional.of(UUID.fromString(id.asText()));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
