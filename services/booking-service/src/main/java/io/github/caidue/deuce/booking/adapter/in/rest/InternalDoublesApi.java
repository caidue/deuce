package io.github.caidue.deuce.booking.adapter.in.rest;

import io.github.caidue.deuce.booking.adapter.in.rest.contract.model.DoublesFailure;
import io.github.caidue.deuce.booking.adapter.in.rest.contract.model.DoublesHold;
import io.github.caidue.deuce.booking.adapter.in.rest.contract.model.DoublesHoldRequest;
import io.github.caidue.deuce.booking.adapter.in.rest.contract.model.DoublesStatus;
import io.github.caidue.deuce.booking.adapter.in.rest.contract.model.Share;
import io.github.caidue.deuce.booking.adapter.in.rest.contract.resources.DoublesBookingsResource;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.ConfirmDoublesBookingUseCase;
import io.github.caidue.deuce.booking.application.command.DoublesBookingResult;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingCommand;
import io.github.caidue.deuce.booking.application.command.FailDoublesBookingUseCase;
import io.github.caidue.deuce.booking.application.command.HeldDoubles;
import io.github.caidue.deuce.booking.application.command.HoldDoublesCommand;
import io.github.caidue.deuce.booking.application.command.HoldDoublesUseCase;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import jakarta.ws.rs.core.Response.Status;
import java.util.UUID;
import org.jboss.resteasy.reactive.RestResponse;

/** Saga participant API from contracts/openapi/booking-service.yaml, used by saga-orchestrator. */
public class InternalDoublesApi implements DoublesBookingsResource {

    private final HoldDoublesUseCase holdDoubles;
    private final ConfirmDoublesBookingUseCase confirmDoubles;
    private final FailDoublesBookingUseCase failDoubles;

    InternalDoublesApi(HoldDoublesUseCase holdDoubles, ConfirmDoublesBookingUseCase confirmDoubles,
                       FailDoublesBookingUseCase failDoubles) {
        this.holdDoubles = holdDoubles;
        this.confirmDoubles = confirmDoubles;
        this.failDoubles = failDoubles;
    }

    @Override
    public DoublesHold holdDoubles(DoublesHoldRequest request) {
        HeldDoubles held = holdDoubles.handle(new HoldDoublesCommand(new BookingId(request.getBookingId()),
                new CourtId(request.getCourtId()), request.getStartsAt().toInstant(),
                request.getPlayerIds().stream().map(PlayerId::new).toList(), request.getSagaType()));
        return new DoublesHold().bookingId(held.bookingId().value())
                .slotEndsAt(held.slotEndsAt().atOffset(java.time.ZoneOffset.UTC))
                .holdExpiresAt(held.holdExpiresAt().atOffset(java.time.ZoneOffset.UTC))
                .priceCents(held.priceCents())
                .shares(held.shares().stream()
                        .map(share -> new Share().playerId(share.player().value()).amountCents(share.amountCents()))
                        .toList());
    }

    @Override
    public DoublesStatus confirmDoubles(UUID bookingId) {
        DoublesBookingResult result = confirmDoubles.handle(new ConfirmDoublesBookingCommand(new BookingId(bookingId)));
        if (result.failed()) {
            throw new jakarta.ws.rs.WebApplicationException(ProblemMappers.problem(Status.CONFLICT,
                    result.failureReason().orElse("FAILED"), "The booking failed").toResponse());
        }
        return status(result);
    }

    @Override
    public DoublesStatus failDoubles(UUID bookingId, DoublesFailure failure) {
        return status(failDoubles.handle(new FailDoublesBookingCommand(new BookingId(bookingId), failure.getReason())));
    }

    private static DoublesStatus status(DoublesBookingResult result) {
        return new DoublesStatus().bookingId(result.bookingId().value()).status(result.status())
                .failureReason(result.failureReason().orElse(null));
    }
}
