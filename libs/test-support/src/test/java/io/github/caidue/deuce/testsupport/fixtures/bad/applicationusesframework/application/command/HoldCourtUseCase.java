package io.github.caidue.deuce.testsupport.fixtures.bad.applicationusesframework.application.command;

import jakarta.ws.rs.core.Response;

public class HoldCourtUseCase {
    public Response handle(HoldCourtCommand command) {
        return Response.accepted().build();
    }
}
