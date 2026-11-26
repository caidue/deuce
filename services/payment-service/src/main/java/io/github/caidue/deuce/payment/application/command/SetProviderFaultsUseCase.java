package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.application.command.port.ProviderControls;
import io.github.caidue.deuce.payment.application.command.port.ProviderFaults;
import jakarta.enterprise.context.ApplicationScoped;

/** Lab control: make the simulated provider decline players, answer slowly, or fail payouts to some payees. */
@ApplicationScoped
public class SetProviderFaultsUseCase {

    private final ProviderControls controls;

    SetProviderFaultsUseCase(ProviderControls controls) {
        this.controls = controls;
    }

    public void handle(SetProviderFaultsCommand command) {
        controls.set(new ProviderFaults(command.declinedPlayers(), command.delayMillis(), command.unreachablePayees()));
    }
}
