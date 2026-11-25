package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.application.command.BookDoublesAnthologyCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesAnthologyUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesEpicCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesEpicUseCase;
import io.github.caidue.deuce.booking.application.command.DoublesBookingResult;
import io.github.caidue.deuce.booking.application.query.GetDoublesBookingQuery;
import io.github.caidue.deuce.booking.application.query.GetDoublesBookingQueryHandler;
import io.github.caidue.deuce.booking.application.query.view.DoublesBookingView;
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
import java.util.UUID;
import org.jboss.resteasy.reactive.RestResponse;

/**
 * Doubles bookings for the UI. Clients send {@code POST /doubles-bookings} with {@code X-Saga-Type};
 * {@link SagaTypeRouting} forwards to the variant's endpoint.
 */
@Path("/doubles-bookings")
public class DoublesBookingResource {

    private final BookDoublesEpicUseCase bookEpic;
    private final BookDoublesAnthologyUseCase bookAnthology;
    private final GetDoublesBookingQueryHandler getDoublesBooking;

    DoublesBookingResource(BookDoublesEpicUseCase bookEpic, BookDoublesAnthologyUseCase bookAnthology,
                           GetDoublesBookingQueryHandler getDoublesBooking) {
        this.bookEpic = bookEpic;
        this.bookAnthology = bookAnthology;
        this.getDoublesBooking = getDoublesBooking;
    }

    /**
     * Epic: waits for the outcome. 201 when confirmed, 409 with the reason when failed, 504 when the saga is
     * still running after the wait (the atomic promise is broken; poll the Location).
     */
    @POST
    @Path("/epic")
    public RestResponse<DoublesBookingResponse> epic(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookEpic.handle(new BookDoublesEpicCommand(new CourtId(request.courtId()),
                request.startsAt(), request.playerIds().stream().map(PlayerId::new).toList()));
        DoublesBookingResponse body = DoublesBookingResponse.of(result, "epic");
        return switch (result.status()) {
            case "CONFIRMED" -> RestResponse.ResponseBuilder.<DoublesBookingResponse>created(location(result))
                    .entity(body).build();
            case "FAILED" -> RestResponse.ResponseBuilder.create(RestResponse.Status.CONFLICT, body).build();
            default -> RestResponse.ResponseBuilder.create(RestResponse.Status.GATEWAY_TIMEOUT, body)
                    .location(location(result)).build();
        };
    }

    /** Anthology: answers 202 PENDING right away; poll the Location for the outcome. */
    @POST
    @Path("/anthology")
    public RestResponse<DoublesBookingResponse> anthology(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookAnthology.handle(new BookDoublesAnthologyCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return RestResponse.ResponseBuilder.create(RestResponse.Status.ACCEPTED, DoublesBookingResponse.of(result, "anthology"))
                .location(location(result)).build();
    }

    @GET
    @Path("/{id}")
    public DoublesBookingView get(@PathParam("id") UUID id) {
        return getDoublesBooking.handle(new GetDoublesBookingQuery(id)).orElseThrow(NotFoundException::new);
    }

    private static URI location(DoublesBookingResult result) {
        return URI.create("/doubles-bookings/" + result.bookingId());
    }
}
