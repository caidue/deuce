package io.github.caidue.deuce.lab.adapter.out.rest;

import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.api.ChargesApi;
import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.api.FaultsApi;
import io.github.caidue.deuce.lab.adapter.out.rest.payment.contract.api.PayoutsApi;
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

    private final PayoutsApi payouts;

    RestPaymentDesk(@RestClient FaultsApi faults, @RestClient ChargesApi charges, @RestClient PayoutsApi payouts) {
        this.faults = faults;
        this.charges = charges;
        this.payouts = payouts;
    }

    @Override
    public void setFaults(List<String> declinedPlayers, int delayMillis, List<String> unreachablePayees) {
        Faults wanted = new Faults().declinedPlayers(declinedPlayers).delayMillis(delayMillis);
        if (!unreachablePayees.isEmpty()) {
            wanted.unreachablePayees(unreachablePayees);
        }
        faults.setFaults(wanted);
    }

    @Override
    public long capturedCents(UUID bookingId) {
        // What the club still holds: captured, less what went back of a partly refunded charge (ADR 0022).
        return charges.listCharges(bookingId).stream()
                .filter(charge -> "CAPTURED".equals(charge.getStatus()) || "PARTIALLY_REFUNDED".equals(charge.getStatus()))
                .mapToLong(charge -> charge.getAmountCents()
                        - (charge.getRefundedCents() == null ? 0 : charge.getRefundedCents()))
                .sum();
    }

    @Override
    public long paidOutCents(UUID reference) {
        return payouts.listPayouts(reference).stream().filter(payout -> "PAID".equals(payout.getStatus()))
                .mapToLong(payout -> payout.getAmountCents()).sum();
    }

    @Override
    public List<ServiceStates.Charge> charges(UUID bookingId) {
        return charges.listCharges(bookingId).stream()
                .map(charge -> new ServiceStates.Charge(charge.getPlayerId(), charge.getStatus()))
                .toList();
    }
}
