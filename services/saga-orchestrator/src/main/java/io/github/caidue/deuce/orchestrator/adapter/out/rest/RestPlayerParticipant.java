package io.github.caidue.deuce.orchestrator.adapter.out.rest;

import io.github.caidue.deuce.orchestrator.adapter.out.rest.player.contract.api.QuotaReservationsApi;
import io.github.caidue.deuce.orchestrator.adapter.out.rest.player.contract.model.QuotaReservationRequest;
import io.github.caidue.deuce.orchestrator.application.command.port.PlayerParticipant;
import io.github.caidue.deuce.orchestrator.application.saga.StepResult;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.WebApplicationException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestPlayerParticipant implements PlayerParticipant {

    private final QuotaReservationsApi quota;

    RestPlayerParticipant(@RestClient QuotaReservationsApi quota) {
        this.quota = quota;
    }

    @Override
    public StepResult reserveQuota(UUID bookingId, List<String> playerIds, String sagaType) {
        try {
            quota.reserveQuota(new QuotaReservationRequest().bookingId(bookingId).playerIds(playerIds).sagaType(sagaType));
            return StepResult.ok();
        } catch (WebApplicationException e) {
            if (Problems.isBusinessAnswer(e, Set.of(409))) {
                return StepResult.rejected(Problems.type(e));
            }
            throw e;
        }
    }

    @Override
    public void releaseQuota(UUID bookingId) {
        quota.releaseQuota(bookingId).close();
    }
}
