package io.github.caidue.deuce.payment.application.command;

import io.github.caidue.deuce.payment.domain.Charge;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

/** Epic saga, step 3: charge one player's share. Idempotent per key. */
@ApplicationScoped
public class ChargePlayerUseCase {

    private final Charging charging;

    ChargePlayerUseCase(Charging charging) {
        this.charging = charging;
    }

    @Transactional
    public Charge handle(ChargePlayerCommand command) {
        return charging.chargeOnce(command.bookingId(), command.playerId(), command.amountCents(),
                command.idempotencyKey());
    }
}
