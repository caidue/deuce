package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.tournament.TournamentEntryChangedV1;
import io.github.caidue.deuce.notification.application.command.NotifyTournamentEntryCommand;
import io.github.caidue.deuce.notification.application.command.NotifyTournamentEntryUseCase;
import io.github.caidue.deuce.notification.domain.Notification.TournamentEntry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/**
 * Consumes TournamentEntryChanged.v1 from tournament.events (ADR 0017); other event types are skipped, the inbox
 * drops redeliveries.
 */
@ApplicationScoped
public class TournamentEntryChangedConsumer {

    static final String HANDLED_TYPE = "TournamentEntryChanged.v1";
    static final String CONSUMER = "notification.tournament-entry";

    private final Inbox inbox;
    private final NotifyTournamentEntryUseCase useCase;
    private final ObjectMapper json;

    TournamentEntryChangedConsumer(Inbox inbox, NotifyTournamentEntryUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("tournament-entry-changed")
    @Transactional
    public void onTournamentEntryChanged(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        TournamentEntryChangedV1 event = json.readValue(record.value(), TournamentEntryChangedV1.class);
        Long position = event.getPosition();
        useCase.handle(new NotifyTournamentEntryCommand(event.getTournamentId(), event.getTournamentName(),
                event.getPlayerId(), entry(event), position == null ? null : position.intValue()));
    }

    private static TournamentEntry entry(TournamentEntryChangedV1 event) {
        return switch (event.getReason()) {
            case ENTERED -> event.getStatus() == TournamentEntryChangedV1.Status.IN_DRAW
                    ? TournamentEntry.ENTERED_DRAW : TournamentEntry.ENTERED_WAITLIST;
            case MOVED_TO_WAITLIST -> TournamentEntry.MOVED_TO_WAITLIST;
            case MOVED_INTO_DRAW -> TournamentEntry.MOVED_INTO_DRAW;
            case WITHDRAWN -> TournamentEntry.WITHDRAWN;
        };
    }
}
