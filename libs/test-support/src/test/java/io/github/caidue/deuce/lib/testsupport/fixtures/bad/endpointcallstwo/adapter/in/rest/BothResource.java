package io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointcallstwo.adapter.in.rest;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointcallstwo.application.command.ACommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointcallstwo.application.command.AUseCase;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointcallstwo.application.command.BCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointcallstwo.application.command.BUseCase;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/both")
public class BothResource {
    private final AUseCase a = new AUseCase();
    private final BUseCase b = new BUseCase();

    @POST
    public void both() {
        a.handle(new ACommand());
        b.handle(new BCommand());
    }
}
