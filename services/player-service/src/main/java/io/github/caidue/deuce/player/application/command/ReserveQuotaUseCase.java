package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.PlayerRepository;
import io.github.caidue.deuce.player.application.command.port.QuotaEventPublisher;
import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import io.github.caidue.deuce.player.domain.QuotaReservation;
import io.github.caidue.deuce.player.domain.QuotaReservation.Decision;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Saga step 2: reserve one booking of quota for every player, all or nothing. Idempotent per booking:
 * a repeated request (Temporal retry, redelivered event) returns the existing reservation.
 */
@ApplicationScoped
public class ReserveQuotaUseCase {

    private final PlayerRepository players;
    private final QuotaReservationRepository reservations;
    private final QuotaEventPublisher events;
    private final Clock clock;

    ReserveQuotaUseCase(PlayerRepository players, QuotaReservationRepository reservations,
                        QuotaEventPublisher events, Clock clock) {
        this.players = players;
        this.reservations = reservations;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public QuotaOutcome handle(ReserveQuotaCommand command) {
        Optional<QuotaReservation> existing = reservations.find(command.bookingId());
        if (existing.isPresent()) {
            return new QuotaOutcome(command.bookingId(), existing.get().playerIds(), Optional.empty());
        }
        Instant now = clock.instant();
        Decision decision = QuotaReservation.decide(command.bookingId(), command.playerIds(), command.slotEndsAt(),
                players.lockForQuota(command.playerIds(), now), command.sagaType(), now);
        decision.reservation().ifPresent(reservations::save);
        events.publish(decision.events());
        return new QuotaOutcome(command.bookingId(), command.playerIds(), decision.rejection());
    }
}
