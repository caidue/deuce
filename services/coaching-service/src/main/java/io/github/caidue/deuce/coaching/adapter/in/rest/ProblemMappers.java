package io.github.caidue.deuce.coaching.adapter.in.rest;

import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.Problem;
import io.github.caidue.deuce.coaching.domain.LessonRefused;
import jakarta.ws.rs.core.Response.Status;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Business answers as RFC 9457 problems; {@code type} is the stable code from the contract. */
class ProblemMappers {

    @ServerExceptionMapper
    RestResponse<Problem> refused(LessonRefused e) {
        Status status = switch (e.reason()) {
            case COACH_NOT_FOUND, LESSON_NOT_FOUND -> Status.NOT_FOUND;
            case COACH_BOOKED, LESSON_NOT_SETTLED, CANCELLATION_TOO_LATE -> Status.CONFLICT;
        };
        return problem(status, e.reason().name(), e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> invalid(InvalidRequest e) {
        return problem(Status.BAD_REQUEST, e.type, e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> notFound(NotFound e) {
        return problem(Status.NOT_FOUND, e.type, e.getMessage());
    }

    private static RestResponse<Problem> problem(Status status, String type, String detail) {
        Problem problem = new Problem().type(type).title(status.getReasonPhrase()).status(status.getStatusCode())
                .detail(detail);
        return RestResponse.ResponseBuilder.create(status, problem).type("application/problem+json").build();
    }
}
