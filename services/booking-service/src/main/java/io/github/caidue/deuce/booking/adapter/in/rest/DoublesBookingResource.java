package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.application.command.BookDoublesAnthologyCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesAnthologyUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesEpicCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesEpicUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesFairyTaleCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesFantasyFictionCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesFantasyFictionUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesParallelCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesParallelUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesPhoneTagCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesPhoneTagUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesTimeTravelCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesTimeTravelUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesFairyTaleUseCase;
import io.github.caidue.deuce.booking.application.command.BookDoublesHorrorStoryCommand;
import io.github.caidue.deuce.booking.application.command.BookDoublesHorrorStoryUseCase;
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
    private final BookDoublesPhoneTagUseCase bookPhoneTag;
    private final BookDoublesFairyTaleUseCase bookFairyTale;
    private final BookDoublesTimeTravelUseCase bookTimeTravel;
    private final BookDoublesFantasyFictionUseCase bookFantasyFiction;
    private final BookDoublesHorrorStoryUseCase bookHorrorStory;
    private final BookDoublesParallelUseCase bookParallel;
    private final BookDoublesAnthologyUseCase bookAnthology;
    private final GetDoublesBookingQueryHandler getDoublesBooking;

    DoublesBookingResource(BookDoublesEpicUseCase bookEpic, BookDoublesPhoneTagUseCase bookPhoneTag,
                           BookDoublesFairyTaleUseCase bookFairyTale, BookDoublesTimeTravelUseCase bookTimeTravel,
                           BookDoublesFantasyFictionUseCase bookFantasyFiction,
                           BookDoublesHorrorStoryUseCase bookHorrorStory, BookDoublesParallelUseCase bookParallel,
                           BookDoublesAnthologyUseCase bookAnthology, GetDoublesBookingQueryHandler getDoublesBooking) {
        this.bookEpic = bookEpic;
        this.bookPhoneTag = bookPhoneTag;
        this.bookFairyTale = bookFairyTale;
        this.bookTimeTravel = bookTimeTravel;
        this.bookFantasyFiction = bookFantasyFiction;
        this.bookHorrorStory = bookHorrorStory;
        this.bookParallel = bookParallel;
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
        return atomic(result, "epic");
    }

    /** Phone Tag: the client waits while booking → player → payment → booking call each other (ADR 0012). */
    @POST
    @Path("/phone-tag")
    public RestResponse<DoublesBookingResponse> phoneTag(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookPhoneTag.handle(new BookDoublesPhoneTagCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return atomic(result, "phone-tag");
    }

    /** Time Travel: the Phone Tag call chain in the background; 202 PENDING at once (ADR 0012). */
    @POST
    @Path("/time-travel")
    public RestResponse<DoublesBookingResponse> timeTravel(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookTimeTravel.handle(new BookDoublesTimeTravelCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return pending(result, "time-travel");
    }

    /** Fairy Tale: holds, starts the orchestrated saga and answers 202 PENDING; poll the Location (ADR 0012). */
    @POST
    @Path("/fairy-tale")
    public RestResponse<DoublesBookingResponse> fairyTale(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookFairyTale.handle(new BookDoublesFairyTaleCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return pending(result, "fairy-tale");
    }

    /** Fantasy Fiction: holds, then the orchestrator finishes with Kafka commands; the client waits (ADR 0012). */
    @POST
    @Path("/fantasy-fiction")
    public RestResponse<DoublesBookingResponse> fantasyFiction(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookFantasyFiction.handle(new BookDoublesFantasyFictionCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return atomic(result, "fantasy-fiction");
    }

    /** Parallel: holds, then the orchestrator commands quota and payment at once; 202 PENDING (ADR 0012). */
    @POST
    @Path("/parallel")
    public RestResponse<DoublesBookingResponse> parallel(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookParallel.handle(new BookDoublesParallelCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return pending(result, "parallel");
    }

    /**
     * Horror Story: the Anthology choreography, but the client waits for the outcome (201 or 409). When the wait runs
     * out the booking fails with TIMED_OUT, even if the participants would still have succeeded (ADR 0012).
     */
    @POST
    @Path("/horror-story")
    public RestResponse<DoublesBookingResponse> horrorStory(@Valid @NotNull DoublesBookingRequest request) {
        DoublesBookingResult result = bookHorrorStory.handle(new BookDoublesHorrorStoryCommand(
                new CourtId(request.courtId()), request.startsAt(),
                request.playerIds().stream().map(PlayerId::new).toList()));
        return atomic(result, "horror-story");
    }

    private static RestResponse<DoublesBookingResponse> pending(DoublesBookingResult result, String sagaType) {
        return RestResponse.ResponseBuilder.create(RestResponse.Status.ACCEPTED, DoublesBookingResponse.of(result, sagaType))
                .location(location(result)).build();
    }

    private static RestResponse<DoublesBookingResponse> atomic(DoublesBookingResult result, String sagaType) {
        DoublesBookingResponse body = DoublesBookingResponse.of(result, sagaType);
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
        return pending(result, "anthology");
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
