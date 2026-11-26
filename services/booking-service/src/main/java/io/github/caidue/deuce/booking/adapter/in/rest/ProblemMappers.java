package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.domain.BookingNotFoundException;
import io.github.caidue.deuce.booking.domain.BookingRejectedException;
import jakarta.persistence.OptimisticLockException;
import jakarta.ws.rs.core.Response.Status;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/** Maps booking rule violations to HTTP responses. */
class ProblemMappers {

    private static final String PROBLEM_JSON = "application/problem+json";

    @ServerExceptionMapper
    RestResponse<Problem> rejected(BookingRejectedException e) {
        Status status = switch (e.reason()) {
            case UNKNOWN_COURT, NOT_ON_FULL_HOUR, OUTSIDE_OPENING_HOURS, SLOT_IN_PAST, INVALID_PLAYERS -> Status.BAD_REQUEST;
            case SLOT_BOOKED, SLOT_HELD, HOLD_EXPIRED, INVALID_STATE, RAINING -> Status.CONFLICT;
        };
        return problem(status, e.reason().name(), e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> notFound(BookingNotFoundException e) {
        return problem(Status.NOT_FOUND, "BOOKING_NOT_FOUND", e.getMessage());
    }

    @ServerExceptionMapper
    RestResponse<Problem> concurrentUpdate(OptimisticLockException e) {
        return problem(Status.CONFLICT, "CONCURRENT_UPDATE", "The booking was changed at the same time. Try again.");
    }

    @ServerExceptionMapper
    RestResponse<Problem> unknownSagaType(UnknownSagaTypeException e) {
        return problem(Status.BAD_REQUEST, "UNKNOWN_SAGA_TYPE", e.getMessage());
    }

    static RestResponse<Problem> problem(Status status, String type, String detail) {
        return RestResponse.ResponseBuilder
                .create(status, new Problem(type, status.getReasonPhrase(), status.getStatusCode(), detail))
                .type(PROBLEM_JSON)
                .build();
    }
}
