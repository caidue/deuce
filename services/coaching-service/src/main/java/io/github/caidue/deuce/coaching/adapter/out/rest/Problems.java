package io.github.caidue.deuce.coaching.adapter.out.rest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

/** Reads the problem type (RFC 9457) of a participant's error answer. */
final class Problems {

    private static final ObjectMapper JSON = new ObjectMapper();

    private Problems() {}

    static String type(WebApplicationException e) {
        Response response = e.getResponse();
        try {
            response.bufferEntity();
            JsonNode problem = JSON.readTree(response.readEntity(String.class));
            return problem.path("type").asText("HTTP_" + response.getStatus());
        } catch (RuntimeException | java.io.IOException unreadable) {
            return "HTTP_" + response.getStatus();
        }
    }

    /** A business answer (4xx) rather than a technical failure (5xx, which is retried). */
    static boolean isAnswer(WebApplicationException e) {
        int status = e.getResponse().getStatus();
        return status >= 400 && status < 500;
    }
}
