package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.application.query.GetCourtAvailabilityQuery;
import io.github.caidue.deuce.booking.application.query.GetCourtAvailabilityQueryHandler;
import io.github.caidue.deuce.booking.application.query.ListCourtsQuery;
import io.github.caidue.deuce.booking.application.query.ListCourtsQueryHandler;
import io.github.caidue.deuce.booking.application.query.view.CourtAvailabilityView;
import io.github.caidue.deuce.booking.application.query.view.CourtView;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import java.time.LocalDate;
import java.util.List;

@Path("/courts")
public class CourtResource {

    private final ListCourtsQueryHandler listCourts;
    private final GetCourtAvailabilityQueryHandler availability;

    CourtResource(ListCourtsQueryHandler listCourts, GetCourtAvailabilityQueryHandler availability) {
        this.listCourts = listCourts;
        this.availability = availability;
    }

    @GET
    public List<CourtView> list() {
        return listCourts.handle(new ListCourtsQuery());
    }

    /** Hourly slots of one day (club local date, e.g. ?date=2026-11-26) and whether they are free. */
    @GET
    @Path("/{id}/availability")
    public CourtAvailabilityView availability(@PathParam("id") String id, @QueryParam("date") @NotNull LocalDate date) {
        return availability.handle(new GetCourtAvailabilityQuery(id, date)).orElseThrow(NotFoundException::new);
    }
}
