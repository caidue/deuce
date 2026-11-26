package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.application.command.port.PlayerRepository;
import io.github.caidue.deuce.player.application.command.port.QuotaEventPublisher;
import io.github.caidue.deuce.player.application.command.port.QuotaReservationRepository;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Report;
import io.github.caidue.deuce.player.application.command.port.SagaStepLog.Step;
import io.github.caidue.deuce.player.domain.QuotaReservation;
import io.github.caidue.deuce.player.domain.QuotaReservation.Decision;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Saga step 2, shared by the use cases that reserve quota (not a use case itself): one booking of quota for every
 * player, all or nothing. Idempotent per booking: a repeated request returns the existing reservation. Joins the
 * caller's transaction, or runs in its own.
 */
@ApplicationScoped
public class QuotaReserving {

    private final PlayerRepository players;
    private final QuotaReservationRepository reservations;
    private final QuotaEventPublisher events;
    private final SagaStepLog steps;
    private final Clock clock;

    QuotaReserving(PlayerRepository players, QuotaReservationRepository reservations, QuotaEventPublisher events,
                   SagaStepLog steps, Clock clock) {
        this.players = players;
        this.reservations = reservations;
        this.events = events;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional
    public QuotaOutcome reserve(ReserveQuotaCommand command) {
        Optional<QuotaReservation> existing = reservations.find(command.bookingId());
        if (existing.isPresent()) {
            return new QuotaOutcome(command.bookingId(), existing.get().playerIds(), Optional.empty());
        }
        Instant now = clock.instant();
        Decision decision = QuotaReservation.decide(command.bookingId(), command.playerIds(), command.slotEndsAt(),
                players.lockForQuota(command.playerIds(), now), command.sagaType(), now);
        decision.reservation().ifPresent(reservations::save);
        events.publish(decision.events());
        Report step = Report.done(command.bookingId(), Step.RESERVE_QUOTA, now).sagaType(command.sagaType());
        steps.record(decision.rejection()
                .map(rejection -> step.player(rejection.playerId(), null).rejected(rejection.reason().name()))
                .orElse(step));
        return new QuotaOutcome(command.bookingId(), command.playerIds(), decision.rejection());
    }
}
