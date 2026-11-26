package io.github.caidue.deuce.payment.adapter.in.rest;

import io.github.caidue.deuce.payment.adapter.in.rest.contract.model.Faults;
import io.github.caidue.deuce.payment.adapter.in.rest.contract.resources.FaultsResource;
import io.github.caidue.deuce.payment.application.command.SetProviderFaultsCommand;
import io.github.caidue.deuce.payment.application.command.SetProviderFaultsUseCase;
import io.github.caidue.deuce.payment.application.query.GetProviderFaultsQuery;
import io.github.caidue.deuce.payment.application.query.GetProviderFaultsQueryHandler;
import io.github.caidue.deuce.payment.application.query.view.FaultsView;
import jakarta.ws.rs.core.Response;
import java.util.ArrayList;
import java.util.Set;

public class FaultsApi implements FaultsResource {

    private final SetProviderFaultsUseCase setFaults;
    private final GetProviderFaultsQueryHandler getFaults;

    FaultsApi(SetProviderFaultsUseCase setFaults, GetProviderFaultsQueryHandler getFaults) {
        this.setFaults = setFaults;
        this.getFaults = getFaults;
    }

    @Override
    public Faults getFaults() {
        FaultsView view = getFaults.handle(new GetProviderFaultsQuery());
        return new Faults().declinedPlayers(new ArrayList<>(view.declinedPlayers())).delayMillis((int) view.delayMillis())
                .unreachablePayees(new ArrayList<>(view.unreachablePayees()));
    }

    @Override
    public Response setFaults(Faults faults) {
        setFaults.handle(new SetProviderFaultsCommand(Set.copyOf(faults.getDeclinedPlayers()), faults.getDelayMillis(),
                faults.getUnreachablePayees() == null ? Set.of() : Set.copyOf(faults.getUnreachablePayees())));
        return Response.noContent().build();
    }
}
