package io.github.caidue.deuce.payment.application.query;

import io.github.caidue.deuce.payment.application.query.port.PayoutReadModel;
import io.github.caidue.deuce.payment.application.query.view.PayoutView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListPayoutsQueryHandler {

    private final PayoutReadModel payouts;

    ListPayoutsQueryHandler(PayoutReadModel payouts) {
        this.payouts = payouts;
    }

    public List<PayoutView> handle(ListPayoutsQuery query) {
        return payouts.forReference(query.reference());
    }
}
