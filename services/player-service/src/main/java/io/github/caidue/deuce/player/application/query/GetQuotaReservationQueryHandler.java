package io.github.caidue.deuce.player.application.query;

import io.github.caidue.deuce.player.application.query.port.PlayerReadModel;
import io.github.caidue.deuce.player.application.query.view.QuotaReservationView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Optional;

@ApplicationScoped
public class GetQuotaReservationQueryHandler {

    private final PlayerReadModel readModel;

    GetQuotaReservationQueryHandler(PlayerReadModel readModel) {
        this.readModel = readModel;
    }

    public Optional<QuotaReservationView> handle(GetQuotaReservationQuery query) {
        return readModel.reservation(query.bookingId());
    }
}
