package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.adapter.in.rest.contract.model.QuotaReservation;
import io.github.caidue.deuce.player.adapter.in.rest.contract.model.QuotaReservationRequest;
import io.github.caidue.deuce.player.adapter.in.rest.contract.resources.QuotaReservationsResource;
import io.github.caidue.deuce.player.application.command.QuotaOutcome;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReleaseQuotaUseCase;
import io.github.caidue.deuce.player.application.command.ReserveQuotaCommand;
import io.github.caidue.deuce.player.application.command.ReserveQuotaUseCase;
import io.github.caidue.deuce.player.application.query.GetQuotaReservationQuery;
import io.github.caidue.deuce.player.application.query.GetQuotaReservationQueryHandler;
import io.github.caidue.deuce.player.application.query.view.QuotaReservationView;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import java.util.UUID;

/** contracts/openapi/player-service.yaml, used by saga-orchestrator (Epic). */
public class QuotaReservationsApi implements QuotaReservationsResource {

    private final ReserveQuotaUseCase reserveQuota;
    private final ReleaseQuotaUseCase releaseQuota;
    private final GetQuotaReservationQueryHandler getReservation;

    QuotaReservationsApi(ReserveQuotaUseCase reserveQuota, ReleaseQuotaUseCase releaseQuota,
                         GetQuotaReservationQueryHandler getReservation) {
        this.reserveQuota = reserveQuota;
        this.releaseQuota = releaseQuota;
        this.getReservation = getReservation;
    }

    @Override
    public QuotaReservation reserveQuota(QuotaReservationRequest request) {
        QuotaOutcome outcome = reserveQuota.handle(
                new ReserveQuotaCommand(request.getBookingId(), request.getPlayerIds(),
                        request.getSlotEndsAt().toInstant(), request.getSagaType()));
        if (!outcome.reserved()) {
            throw new QuotaRejectedException(outcome.rejection().orElseThrow());
        }
        return new QuotaReservation().bookingId(outcome.bookingId()).playerIds(outcome.playerIds());
    }

    @Override
    public QuotaReservation getQuotaReservation(UUID bookingId) {
        QuotaReservationView view = getReservation.handle(new GetQuotaReservationQuery(bookingId))
                .filter(reservation -> reservation.status().equals("ACTIVE"))
                .orElseThrow(NotFoundException::new);
        return new QuotaReservation().bookingId(view.bookingId()).playerIds(view.playerIds());
    }

    @Override
    public Response releaseQuota(UUID bookingId) {
        releaseQuota.handle(new ReleaseQuotaCommand(bookingId));
        return Response.noContent().build();
    }
}
