package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.application.command.CancelBookingCommand;
import io.github.caidue.deuce.booking.application.command.CancelBookingUseCase;
import io.github.caidue.deuce.booking.application.command.ConfirmBookingCommand;
import io.github.caidue.deuce.booking.application.command.ConfirmBookingUseCase;
import io.github.caidue.deuce.booking.application.command.HeldCourt;
import io.github.caidue.deuce.booking.application.command.HoldCourtCommand;
import io.github.caidue.deuce.booking.application.command.HoldCourtUseCase;
import io.github.caidue.deuce.booking.application.query.GetBookingQuery;
import io.github.caidue.deuce.booking.application.query.GetBookingQueryHandler;
import io.github.caidue.deuce.booking.application.query.view.BookingView;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import java.net.URI;
import java.util.Optional;
import java.util.UUID;
import org.jboss.resteasy.reactive.RestResponse;

@Path("/bookings")
public class BookingResource {

    private final HoldCourtUseCase holdCourt;
    private final ConfirmBookingUseCase confirmBooking;
    private final CancelBookingUseCase cancelBooking;
    private final GetBookingQueryHandler getBooking;

    BookingResource(
            HoldCourtUseCase holdCourt,
            ConfirmBookingUseCase confirmBooking,
            CancelBookingUseCase cancelBooking,
            GetBookingQueryHandler getBooking) {
        this.holdCourt = holdCourt;
        this.confirmBooking = confirmBooking;
        this.cancelBooking = cancelBooking;
        this.getBooking = getBooking;
    }

    /** Holds a slot for the player. The booking must be confirmed before the hold expires. */
    @POST
    public RestResponse<HoldCourtResponse> hold(@Valid @NotNull HoldCourtRequest request) {
        HeldCourt held = holdCourt.handle(new HoldCourtCommand(new CourtId(request.courtId()), request.startsAt(),
                new PlayerId(request.playerId()), Optional.ofNullable(request.bookingId()).map(BookingId::new)));
        HoldCourtResponse body = new HoldCourtResponse(held.bookingId().value(), held.holdExpiresAt());
        return held.repeated()
                ? RestResponse.ok(body)
                : RestResponse.ResponseBuilder.<HoldCourtResponse>created(URI.create("/bookings/" + held.bookingId().value()))
                        .entity(body).build();
    }

    @GET
    @Path("/{id}")
    public BookingView get(@PathParam("id") UUID id) {
        return getBooking.handle(new GetBookingQuery(id)).orElseThrow(NotFoundException::new);
    }

    @POST
    @Path("/{id}/confirmation")
    public void confirm(@PathParam("id") UUID id) {
        confirmBooking.handle(new ConfirmBookingCommand(new BookingId(id)));
    }

    @POST
    @Path("/{id}/cancellation")
    public void cancel(@PathParam("id") UUID id) {
        cancelBooking.handle(new CancelBookingCommand(new BookingId(id)));
    }
}
