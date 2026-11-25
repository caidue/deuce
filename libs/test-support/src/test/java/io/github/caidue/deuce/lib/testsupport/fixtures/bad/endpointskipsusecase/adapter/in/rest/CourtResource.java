package io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointskipsusecase.adapter.in.rest;

import io.github.caidue.deuce.lib.testsupport.fixtures.bad.endpointskipsusecase.application.command.port.Courts;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;

@Path("/courts")
public class CourtResource {
    private final Courts courts;

    public CourtResource(Courts courts) {
        this.courts = courts;
    }

    @POST
    public void hold() {
        courts.hold("c1");
    }
}
