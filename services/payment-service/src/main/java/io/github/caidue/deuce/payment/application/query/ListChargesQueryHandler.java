package io.github.caidue.deuce.payment.application.query;

import io.github.caidue.deuce.payment.application.query.port.ChargeReadModel;
import io.github.caidue.deuce.payment.application.query.view.ChargeView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListChargesQueryHandler {

    private final ChargeReadModel readModel;

    ListChargesQueryHandler(ChargeReadModel readModel) {
        this.readModel = readModel;
    }

    public List<ChargeView> handle(ListChargesQuery query) {
        return readModel.forBooking(query.bookingId());
    }
}
