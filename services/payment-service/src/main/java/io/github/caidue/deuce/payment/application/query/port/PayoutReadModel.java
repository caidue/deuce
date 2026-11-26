package io.github.caidue.deuce.payment.application.query.port;

import io.github.caidue.deuce.payment.application.query.view.PayoutView;
import java.util.List;
import java.util.UUID;

public interface PayoutReadModel {

    List<PayoutView> forReference(UUID reference);
}
