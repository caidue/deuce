package io.github.caidue.deuce.payment.application.query.port;

import io.github.caidue.deuce.payment.application.query.view.ChargeView;
import java.util.List;
import java.util.UUID;

public interface ChargeReadModel {

    List<ChargeView> forBooking(UUID bookingId);
}
