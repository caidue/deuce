package io.github.caidue.deuce.payment.application.query.port;

import io.github.caidue.deuce.payment.application.query.view.FaultsView;

public interface FaultsReadModel {

    FaultsView current();
}
