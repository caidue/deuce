package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.coaching.LessonBookedV1;
import io.github.caidue.deuce.notification.application.command.NotifyLessonBookedCommand;
import io.github.caidue.deuce.notification.application.command.NotifyLessonBookedUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes LessonBooked.v1 from coaching.events (ADR 0020); other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class LessonBookedConsumer {

    static final String HANDLED_TYPE = "LessonBooked.v1";
    static final String CONSUMER = "notification.lesson-booked";

    private final Inbox inbox;
    private final NotifyLessonBookedUseCase useCase;
    private final ObjectMapper json;

    LessonBookedConsumer(Inbox inbox, NotifyLessonBookedUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("lesson-booked")
    @Transactional
    public void onLessonBooked(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        LessonBookedV1 event = json.readValue(record.value(), LessonBookedV1.class);
        useCase.handle(new NotifyLessonBookedCommand(event.getLessonId(), event.getPlayerId(), event.getCoachName(),
                event.getCourtId(), event.getStartsAt(), event.getPriceCents()));
    }
}
