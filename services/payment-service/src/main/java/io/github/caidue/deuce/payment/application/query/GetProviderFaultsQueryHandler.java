package io.github.caidue.deuce.payment.application.query;

import io.github.caidue.deuce.payment.application.query.port.FaultsReadModel;
import io.github.caidue.deuce.payment.application.query.view.FaultsView;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class GetProviderFaultsQueryHandler {

    private final FaultsReadModel readModel;

    GetProviderFaultsQueryHandler(FaultsReadModel readModel) {
        this.readModel = readModel;
    }

    public FaultsView handle(GetProviderFaultsQuery query) {
        return readModel.current();
    }
}
