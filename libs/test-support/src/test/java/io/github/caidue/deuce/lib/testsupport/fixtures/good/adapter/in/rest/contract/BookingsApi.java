package io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.rest.contract;

import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;

/** Stands for an interface generated from contracts/openapi (contract first). */
@Path("/bookings/{id}/cancel")
public interface BookingsApi {
    @POST
    void cancel(@PathParam("id") String id);
}
