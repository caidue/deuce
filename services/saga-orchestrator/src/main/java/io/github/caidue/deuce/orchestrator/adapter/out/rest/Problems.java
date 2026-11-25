package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import jakarta.ws.rs.WebApplicationException;
import java.util.Map;
import java.util.Set;

/**
 * Tells business answers (4xx with a problem type, never retried) from technical failures (5xx, timeouts,
 * connection errors), which are rethrown so that Temporal retries the step.
 */
final class Problems {

    private Problems() {}

    static boolean isBusinessAnswer(WebApplicationException e, Set<Integer> statuses) {
        return statuses.contains(e.getResponse().getStatus());
    }

    static String type(WebApplicationException e) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> problem = e.getResponse().readEntity(Map.class);
            Object type = problem.get("type");
            return type == null ? "HTTP_" + e.getResponse().getStatus() : type.toString();
        } catch (RuntimeException unreadable) {
            return "HTTP_" + e.getResponse().getStatus();
        }
    }
}
