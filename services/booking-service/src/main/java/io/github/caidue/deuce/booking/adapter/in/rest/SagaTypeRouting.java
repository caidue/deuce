package io.github.caidue.deuce.booking.adapter.in.rest;

import jakarta.ws.rs.container.ContainerRequestContext;
import java.net.URI;
import java.util.List;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;

/**
 * The saga switch (PLAN §5): {@code POST /doubles-bookings} with {@code X-Saga-Type: epic} is routed to
 * {@code POST /doubles-bookings/epic} before JAX-RS picks a resource method. So the header selects the variant,
 * and every variant is still its own endpoint with its own use case (ADR 0006, ADR 0010).
 */
class SagaTypeRouting {

    static final String HEADER = "X-Saga-Type";
    static final List<String> SUPPORTED = List.of("epic", "phone-tag", "fairy-tale", "time-travel", "fantasy-fiction",
            "horror-story", "parallel", "anthology");

    @ServerRequestFilter(preMatching = true)
    void route(ContainerRequestContext request) {
        if (!"POST".equals(request.getMethod()) || !"doubles-bookings".equals(trimSlashes(request.getUriInfo().getPath()))) {
            return;
        }
        String sagaType = request.getHeaderString(HEADER);
        if (sagaType == null || !SUPPORTED.contains(sagaType.toLowerCase())) {
            throw new UnknownSagaTypeException(sagaType);
        }
        URI uri = request.getUriInfo().getRequestUriBuilder().path(sagaType.toLowerCase()).build();
        request.setRequestUri(uri);
    }

    private static String trimSlashes(String path) {
        return path.replaceAll("^/+|/+$", "");
    }
}
