package io.github.caidue.deuce.lab.adapter.in.rest;

import io.github.caidue.deuce.lab.application.query.GetSagaStepsQuery;
import io.github.caidue.deuce.lab.application.query.GetSagaStepsQueryHandler;
import io.github.caidue.deuce.lab.application.query.view.StepView;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import java.util.List;
import java.util.UUID;

/** The steps of any saga (saga id = booking id), also of bookings the lab did not start. */
@Path("/lab/sagas")
public class SagaStepsResource {

    private final GetSagaStepsQueryHandler getSteps;

    SagaStepsResource(GetSagaStepsQueryHandler getSteps) {
        this.getSteps = getSteps;
    }

    @GET
    @Path("/{id}/steps")
    public List<StepView> steps(@PathParam("id") UUID sagaId) {
        return getSteps.handle(new GetSagaStepsQuery(sagaId));
    }
}
