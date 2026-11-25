package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.adapter.in.rest.contract.model.Problem;
import jakarta.ws.rs.core.Response.Status;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

class ProblemMappers {

    @ServerExceptionMapper
    RestResponse<Problem> rejected(QuotaRejectedException e) {
        Problem problem = new Problem()
                .type(e.rejection.reason().name())
                .title(Status.CONFLICT.getReasonPhrase())
                .status(Status.CONFLICT.getStatusCode())
                .detail(e.getMessage());
        return RestResponse.ResponseBuilder.create(Status.CONFLICT, problem).type("application/problem+json").build();
    }
}
