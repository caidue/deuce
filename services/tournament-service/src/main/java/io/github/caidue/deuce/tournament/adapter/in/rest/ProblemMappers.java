package io.github.caidue.deuce.tournament.adapter.in.rest;

import io.github.caidue.deuce.tournament.adapter.in.rest.contract.model.Problem;
import io.github.caidue.deuce.tournament.domain.EntryRefused;
import jakarta.ws.rs.core.Response.Status;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Business answers as RFC 9457 problems; {@code type} is the stable code from the contract. */
class ProblemMappers {

    @ServerExceptionMapper
    RestResponse<Problem> refused(EntryRefused e) {
        Status status = switch (e.reason()) {
            case TOURNAMENT_NOT_FOUND, PLAYER_NOT_FOUND, NOT_ENTERED -> Status.NOT_FOUND;
            case NOT_A_MEMBER -> Status.FORBIDDEN;
            case ENTRIES_CLOSED, ALREADY_ENTERED, TOURNAMENT_STARTED -> Status.CONFLICT;
        };
        return problem(status, e.reason().name(), e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> notFound(NotFound e) {
        return problem(Status.NOT_FOUND, e.type, e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> invalid(IllegalArgumentException e) {
        return problem(Status.BAD_REQUEST, "INVALID_TOURNAMENT", e.getMessage());
    }

    private static RestResponse<Problem> problem(Status status, String type, String detail) {
        Problem problem = new Problem().type(type).title(status.getReasonPhrase()).status(status.getStatusCode())
                .detail(detail);
        return RestResponse.ResponseBuilder.create(status, problem).type("application/problem+json").build();
    }
}
