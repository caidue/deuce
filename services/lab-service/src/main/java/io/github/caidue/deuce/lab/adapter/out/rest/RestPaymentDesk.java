package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.api.ChargesApi;
import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.api.FaultsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.model.Faults;
import io.github.caidue.deuce.lab.application.command.port.PaymentDesk;
import io.github.caidue.deuce.lab.domain.ServiceStates;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.rest.client.inject.RestClient;

@ApplicationScoped
class RestPaymentDesk implements PaymentDesk {

    private final FaultsApi faults;
    private final ChargesApi charges;

    RestPaymentDesk(@RestClient FaultsApi faults, @RestClient ChargesApi charges) {
        this.faults = faults;
        this.charges = charges;
    }

    @Override
    public void setFaults(List<String> declinedPlayers, int delayMillis) {
        faults.setFaults(new Faults().declinedPlayers(declinedPlayers).delayMillis(delayMillis));
    }

    @Override
    public List<ServiceStates.Charge> charges(UUID bookingId) {
        return charges.listCharges(bookingId).stream()
                .map(charge -> new ServiceStates.Charge(charge.getPlayerId(), charge.getStatus()))
                .toList();
    }
}
