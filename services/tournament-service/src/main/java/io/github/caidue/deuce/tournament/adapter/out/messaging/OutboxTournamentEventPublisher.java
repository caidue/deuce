package io.github.caidue.deuce.tournament.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.tournament.adapter.out.messaging.contract.TournamentEntryChangedV1;
import io.github.caidue.deuce.tournament.application.command.port.TournamentEventPublisher;
import io.github.caidue.deuce.tournament.domain.EntryChange;
import io.github.caidue.deuce.tournament.domain.Tournament;
import io.debezium.outbox.quarkus.ExportedEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import java.time.Instant;
import java.util.List;

/** Maps entry changes to contracts/events/tournament and writes them to the outbox (ADR 0009). */
@ApplicationScoped
class OutboxTournamentEventPublisher implements TournamentEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxTournamentEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void entriesChanged(Tournament tournament, List<EntryChange> changes, Instant at) {
        changes.forEach(change -> outbox.fire(toOutboxEvent(tournament, change, at)));
    }

    TournamentOutboxEvent toOutboxEvent(Tournament tournament, EntryChange change, Instant at) {
        TournamentEntryChangedV1 event = new TournamentEntryChangedV1()
                .withTournamentId(tournament.id())
                .withTournamentName(tournament.name())
                .withPlayerId(change.playerId())
                .withStatus(TournamentEntryChangedV1.Status.fromValue(change.status().name()))
                .withReason(TournamentEntryChangedV1.Reason.fromValue(change.reason().name()))
                .withOccurredAt(at);
        change.position().ifPresent(position -> event.setPosition((long) position));
        return new TournamentOutboxEvent(tournament.id().toString(), "TournamentEntryChanged.v1", at,
                json.valueToTree(event));
    }
}
