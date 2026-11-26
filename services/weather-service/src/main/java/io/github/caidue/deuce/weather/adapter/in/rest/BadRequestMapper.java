package io.github.caidue.deuce.weather.adapter.in.rest;

import jakarta.ws.rs.core.Response;
import java.util.Map;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

class BadRequestMapper {

    @ServerExceptionMapper
    Response invalidRain(IllegalArgumentException e) {
        return Response.status(400).type("application/problem+json")
                .entity(Map.of("type", "INVALID_RAIN", "status", 400, "detail", e.getMessage())).build();
    }
}
