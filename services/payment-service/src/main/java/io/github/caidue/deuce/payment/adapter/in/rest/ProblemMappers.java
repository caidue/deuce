package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.domain.NotPaidOut;
import io.github.caidue.deuce.payment.domain.PayeeUnreachable;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Problem;
import jakarta.ws.rs.core.Response.Status;
import org.jboss.resteasy.reactive.RestResponse;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

class ProblemMappers {

    @ServerExceptionMapper
    RestResponse<Problem> declined(PaymentDeclinedException e) {
        Problem problem = new Problem().type("PAYMENT_DECLINED").title(Status.PAYMENT_REQUIRED.getReasonPhrase())
                .status(Status.PAYMENT_REQUIRED.getStatusCode()).detail(e.getMessage());
        return RestResponse.ResponseBuilder.create(Status.PAYMENT_REQUIRED, problem).type("application/problem+json").build();
    }

    @ServerExceptionMapper
    RestResponse<Problem> notPaidOut(NotPaidOut e) {
        Problem problem = new Problem().type("NOT_PAID_OUT").title(Status.CONFLICT.getReasonPhrase())
                .status(Status.CONFLICT.getStatusCode()).detail(e.getMessage());
        return RestResponse.ResponseBuilder.create(Status.CONFLICT, problem).type("application/problem+json").build();
    }

    @ServerExceptionMapper
    RestResponse<Problem> unreachable(PayeeUnreachable e) {
        Problem problem = new Problem().type("PAYEE_UNREACHABLE").title(Status.SERVICE_UNAVAILABLE.getReasonPhrase())
                .status(Status.SERVICE_UNAVAILABLE.getStatusCode()).detail(e.getMessage());
        return RestResponse.ResponseBuilder.create(Status.SERVICE_UNAVAILABLE, problem).type("application/problem+json")
                .build();
    }
}
