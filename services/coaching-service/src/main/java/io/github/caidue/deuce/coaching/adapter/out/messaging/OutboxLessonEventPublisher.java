package io.github.caidue.deuce.coaching.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.caidue.deuce.coaching.adapter.out.messaging.contract.LessonBookedV1;
import io.github.caidue.deuce.coaching.adapter.out.messaging.contract.LessonCancelledV1;
import io.github.caidue.deuce.coaching.adapter.out.messaging.contract.LessonFailedV1;
import io.github.caidue.deuce.coaching.application.command.port.LessonEventPublisher;
import io.github.caidue.deuce.coaching.domain.Lesson;
import io.github.caidue.deuce.coaching.domain.LessonEvent;
import io.debezium.outbox.quarkus.ExportedEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;

/** Maps lesson events to contracts/events/coaching and writes them to the outbox (ADR 0009, ADR 0020). */
@ApplicationScoped
class OutboxLessonEventPublisher implements LessonEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxLessonEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(LessonEvent event) {
        outbox.fire(toOutboxEvent(event));
    }

    CoachingOutboxEvent toOutboxEvent(LessonEvent event) {
        Lesson lesson = event.lesson();
        Object payload = switch (event) {
            case LessonEvent.Booked booked -> new LessonBookedV1().withLessonId(lesson.id())
                    .withCoachId(lesson.coachId()).withCoachName(booked.coach().name()).withPlayerId(lesson.playerId())
                    .withCourtId(lesson.courtId()).withStartsAt(lesson.startsAt()).withPriceCents(lesson.priceCents())
                    .withOccurredAt(booked.occurredAt());
            case LessonEvent.Cancelled cancelled -> new LessonCancelledV1().withLessonId(lesson.id())
                    .withCoachId(lesson.coachId()).withCoachName(cancelled.coach().name()).withPlayerId(lesson.playerId())
                    .withCourtId(lesson.courtId()).withStartsAt(lesson.startsAt()).withRefundCents(lesson.refundCents())
                    .withFeeCents(lesson.cancellationFeeCents()).withOccurredAt(cancelled.occurredAt());
            case LessonEvent.Failed failed -> new LessonFailedV1().withLessonId(lesson.id())
                    .withCoachId(lesson.coachId()).withCoachName(failed.coach().name()).withPlayerId(lesson.playerId())
                    .withCourtId(lesson.courtId()).withStartsAt(lesson.startsAt()).withReason(lesson.failureReason())
                    .withOccurredAt(failed.occurredAt());
        };
        String type = switch (event) {
            case LessonEvent.Booked ignored -> "LessonBooked.v1";
            case LessonEvent.Cancelled ignored -> "LessonCancelled.v1";
            case LessonEvent.Failed ignored -> "LessonFailed.v1";
        };
        return new CoachingOutboxEvent(lesson.id().toString(), type, event.occurredAt(), json.valueToTree(payload));
    }
}
