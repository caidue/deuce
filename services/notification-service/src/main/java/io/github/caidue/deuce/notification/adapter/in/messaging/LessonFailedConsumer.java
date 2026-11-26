package io.github.caidue.deuce.notification.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.lib.inbox.Inbox;
import io.github.caidue.deuce.notification.adapter.in.messaging.contract.coaching.LessonFailedV1;
import io.github.caidue.deuce.notification.application.command.NotifyLessonFailedCommand;
import io.github.caidue.deuce.notification.application.command.NotifyLessonFailedUseCase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.eclipse.microprofile.reactive.messaging.Incoming;

/** Consumes LessonFailed.v1 from coaching.events (ADR 0020); other event types are skipped, the inbox drops redeliveries. */
@ApplicationScoped
public class LessonFailedConsumer {

    static final String HANDLED_TYPE = "LessonFailed.v1";
    static final String CONSUMER = "notification.lesson-failed";

    private final Inbox inbox;
    private final NotifyLessonFailedUseCase useCase;
    private final ObjectMapper json;

    LessonFailedConsumer(Inbox inbox, NotifyLessonFailedUseCase useCase, ObjectMapper json) {
        this.inbox = inbox;
        this.useCase = useCase;
        this.json = json;
    }

    @Incoming("lesson-failed")
    @Transactional
    public void onLessonFailed(ConsumerRecord<String, String> record) throws JsonProcessingException {
        if (!HANDLED_TYPE.equals(EventHeaders.header(record, "eventType"))
                || !inbox.firstDelivery(EventHeaders.header(record, "id"), CONSUMER)) {
            return;
        }
        LessonFailedV1 event = json.readValue(record.value(), LessonFailedV1.class);
        useCase.handle(new NotifyLessonFailedCommand(event.getLessonId(), event.getPlayerId(), event.getCoachName(),
                event.getStartsAt(), event.getReason()));
    }
}
