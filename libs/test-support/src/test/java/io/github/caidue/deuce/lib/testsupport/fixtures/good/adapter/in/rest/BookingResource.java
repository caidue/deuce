package io.github.caidue.deuce.lib.testsupport.fixtures.good.adapter.in.rest;

import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.HoldCourtCommand;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.command.HoldCourtUseCase;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.view.BookingView;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.GetBookingQuery;
import io.github.caidue.deuce.lib.testsupport.fixtures.good.application.query.GetBookingQueryHandler;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.NotFoundException;

@Path("/bookings/{id}")
public class BookingResource {
    private final HoldCourtUseCase holdCourt;
    private final GetBookingQueryHandler getBooking;

    public BookingResource(HoldCourtUseCase holdCourt, GetBookingQueryHandler getBooking) {
        this.holdCourt = holdCourt;
        this.getBooking = getBooking;
    }

    @POST
    @Path("/hold")
    public void hold(@PathParam("id") String id) {
        holdCourt.handle(new HoldCourtCommand(id));
    }

    @GET
    public BookingView get(@PathParam("id") String id) {
        return getBooking.handle(new GetBookingQuery(id)).orElseThrow(NotFoundException::new);
    }
}
