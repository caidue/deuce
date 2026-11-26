package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.coaching.LessonCancelledV1;
import io.github.caidue.deuce.notification.application.command.NotifyLessonCancelledCommand;
import io.github.caidue.deuce.notification.application.command.NotifyLessonCancelledUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes LessonCancelled.v1 from coaching.events (ADR 0021); other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class LessonCancelledConsumer {

    static final String HANDLED_TYPE = "LessonCancelled.v1";
    static final String CONSUMER = "notification.lesson-cancelled";

    private final Inbox inbox;
    private final NotifyLessonCancelledUseCase useCase;
    private final ObjectMapper json;

    LessonCancelledConsumer(Inbox inbox, NotifyLessonCancelledUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("lesson-cancelled")
    @Transactional
    public void onLessonCancelled(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        LessonCancelledV1 event = json.readValue(record.value(), LessonCancelledV1.class);
        useCase.handle(new NotifyLessonCancelledCommand(event.getLessonId(), event.getPlayerId(), event.getCoachName(),
                event.getStartsAt(), event.getRefundCents(), event.getFeeCents() == null ? 0 : event.getFeeCents()));
    }
}
