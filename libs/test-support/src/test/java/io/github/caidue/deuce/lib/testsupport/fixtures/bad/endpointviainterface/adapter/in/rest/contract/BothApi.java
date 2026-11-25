package io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointviainterface.adapter.in.rest.contract;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/both")
public interface BothApi {
    @POST
    void both();
}
