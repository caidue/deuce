package io.github.caidue.deuce.booking.adapter.out.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.debezium.outbox.quarkus.ExportedEvent;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.BookingCancelledV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.BookingConfirmedV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.BookingHeldV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.BookingMovedIndoorsV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.BookingRainedOutV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.DoublesBookingCancelledV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.DoublesBookingConfirmedV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.DoublesBookingFailedV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.DoublesBookingRequestedV1;
import io.github.caidue.deuce.booking.adapter.out.messaging.contract.Participant;
import io.github.caidue.deuce.booking.application.command.port.BookingEventPublisher;
import io.github.caidue.deuce.booking.domain.BookingEvent;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingHeld;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingMovedIndoors;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingRainedOut;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingFailed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingRequested;
import io.github.caidue.deuce.booking.domain.PlayerId;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import java.util.List;

/**
 * Maps domain events to the contracts in contracts/events/booking and writes them to the outbox table
 * in the caller's transaction ({@code debezium-quarkus-outbox} observes the CDI event and inserts the row).
 * The event type is the contract name plus major version, e.g. {@code BookingHeld.v1}.
 */
@ApplicationScoped
class OutboxBookingEventPublisher implements BookingEventPublisher {

    private final Event<ExportedEvent<?, ?>> outbox;
    private final ObjectMapper json;

    OutboxBookingEventPublisher(Event<ExportedEvent<?, ?>> outbox, ObjectMapper json) {
        this.outbox = outbox;
        this.json = json;
    }

    @Override
    public void publish(List<BookingEvent> events) {
        events.forEach(event -> outbox.fire(toOutboxEvent(event)));
    }

    /** The row the outbox stores and Debezium publishes; also what the message contract tests verify. */
    BookingOutboxEvent toOutboxEvent(BookingEvent event) {
        Object payload = switch (event) {
            case BookingHeld held -> new BookingHeldV1()
                    .withBookingId(held.bookingId().value())
                    .withCourtId(held.slot().court().value())
                    .withPlayerId(held.player().value())
                    .withStartsAt(held.slot().startsAt())
                    .withEndsAt(held.slot().endsAt())
                    .withHoldExpiresAt(held.holdExpiresAt())
                    .withOccurredAt(held.occurredAt());
            case BookingConfirmed confirmed -> new BookingConfirmedV1()
                    .withBookingId(confirmed.bookingId().value())
                    .withCourtId(confirmed.slot().court().value())
                    .withPlayerId(confirmed.player().value())
                    .withStartsAt(confirmed.slot().startsAt())
                    .withEndsAt(confirmed.slot().endsAt())
                    .withOccurredAt(confirmed.occurredAt());
            case BookingCancelled cancelled -> new BookingCancelledV1()
                    .withBookingId(cancelled.bookingId().value())
                    .withCourtId(cancelled.slot().court().value())
                    .withPlayerId(cancelled.player().value())
                    .withStartsAt(cancelled.slot().startsAt())
                    .withEndsAt(cancelled.slot().endsAt())
                    .withOccurredAt(cancelled.occurredAt());
            case DoublesBookingRequested requested -> new DoublesBookingRequestedV1()
                    .withBookingId(requested.bookingId().value())
                    .withSagaType(requested.sagaType())
                    .withCourtId(requested.slot().court().value())
                    .withStartsAt(requested.slot().startsAt())
                    .withEndsAt(requested.slot().endsAt())
                    .withHoldExpiresAt(requested.holdExpiresAt())
                    .withPriceCents(requested.priceCents())
                    .withParticipants(requested.shares().stream()
                            .map(share -> new Participant().withPlayerId(share.player().value())
                                    .withShareCents(share.amountCents()))
                            .toList())
                    .withOccurredAt(requested.occurredAt());
            case DoublesBookingConfirmed confirmed -> new DoublesBookingConfirmedV1()
                    .withBookingId(confirmed.bookingId().value())
                    .withSagaType(confirmed.sagaType())
                    .withCourtId(confirmed.slot().court().value())
                    .withStartsAt(confirmed.slot().startsAt())
                    .withEndsAt(confirmed.slot().endsAt())
                    .withPlayerIds(confirmed.players().stream().map(PlayerId::value).toList())
                    .withOccurredAt(confirmed.occurredAt());
            case BookingRainedOut rainedOut -> new BookingRainedOutV1()
                    .withBookingId(rainedOut.bookingId().value())
                    .withCourtId(rainedOut.slot().court().value())
                    .withStartsAt(rainedOut.slot().startsAt())
                    .withPlayerIds(rainedOut.players().stream().map(PlayerId::value).toList())
                    .withOccurredAt(rainedOut.occurredAt());
            case BookingMovedIndoors moved -> new BookingMovedIndoorsV1()
                    .withBookingId(moved.bookingId().value())
                    .withCourtId(moved.slot().court().value())
                    .withFromCourtId(moved.from().value())
                    .withStartsAt(moved.slot().startsAt())
                    .withPlayerIds(moved.players().stream().map(PlayerId::value).toList())
                    .withOccurredAt(moved.occurredAt());
            case DoublesBookingCancelled cancelled -> new DoublesBookingCancelledV1()
                    .withBookingId(cancelled.bookingId().value())
                    .withCourtId(cancelled.slot().court().value())
                    .withStartsAt(cancelled.slot().startsAt())
                    .withPlayerIds(cancelled.players().stream().map(PlayerId::value).toList())
                    .withSagaType(cancelled.sagaType())
                    .withReason(cancelled.reason())
                    .withOccurredAt(cancelled.occurredAt());
            case DoublesBookingFailed failed -> new DoublesBookingFailedV1()
                    .withBookingId(failed.bookingId().value())
                    .withSagaType(failed.sagaType())
                    .withReason(failed.reason())
                    .withPlayerIds(failed.players().stream().map(PlayerId::value).toList())
                    .withOccurredAt(failed.occurredAt());
        };
        return new BookingOutboxEvent(event.bookingId().toString(), eventType(event), event.occurredAt(),
                json.valueToTree(payload));
    }

    static String eventType(BookingEvent event) {
        return switch (event) {
            case BookingHeld ignored -> "BookingHeld.v1";
            case BookingConfirmed ignored -> "BookingConfirmed.v1";
            case BookingCancelled ignored -> "BookingCancelled.v1";
            case DoublesBookingRequested ignored -> "DoublesBookingRequested.v1";
            case DoublesBookingConfirmed ignored -> "DoublesBookingConfirmed.v1";
            case DoublesBookingFailed ignored -> "DoublesBookingFailed.v1";
            case BookingRainedOut ignored -> "BookingRainedOut.v1";
            case BookingMovedIndoors ignored -> "BookingMovedIndoors.v1";
            case DoublesBookingCancelled ignored -> "DoublesBookingCancelled.v1";
        };
    }
}
