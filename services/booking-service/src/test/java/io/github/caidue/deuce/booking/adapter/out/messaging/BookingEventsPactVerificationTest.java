package io.github.caidue.deuce.booking.adapter.out.messaging;

import au.com.dius.pact.provider.MessageAndMetadata;
import au.com.dius.pact.provider.PactVerifyProvider;
import au.com.dius.pact.provider.junit5.MessageTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.caidue.deuce.booking.domain.BookingEvent;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingHeld;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingMovedIndoors;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingRainedOut;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingFailed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingRequested;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import io.github.caidue.deuce.booking.domain.Share;
import io.github.caidue.deuce.booking.domain.Slot;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Provider side of the message contracts on booking.events (ADR 0008): every event a consumer expects from
 * booking-service, produced by the real outbox mapping as Debezium publishes it (payload as value, type as eventType).
 */
@QuarkusTest
@Provider("booking-service-events")
@PactFolder("../../contracts/pacts")
class BookingEventsPactVerificationTest {

    private static final BookingId BOOKING = BookingId.newId();
    private static final Slot SLOT = new Slot(new CourtId("clay-1"), Instant.parse("2030-06-02T08:00:00Z"));
    private static final List<PlayerId> PLAYERS = List.of(new PlayerId("ana"), new PlayerId("ben"),
            new PlayerId("carla"), new PlayerId("dan"));
    private static final Instant NOW = Instant.parse("2030-06-01T10:00:00.123Z");

    @Inject
    OutboxBookingEventPublisher publisher;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new MessageTestTarget());
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void honoursTheConsumersContract(PactVerificationContext context) {
        context.verifyInteraction();
    }

    @PactVerifyProvider("a BookingHeld event")
    MessageAndMetadata held() {
        return message(new BookingHeld(BOOKING, SLOT, PLAYERS.getFirst(), NOW.plusSeconds(300), NOW));
    }

    @PactVerifyProvider("a BookingCancelled event")
    MessageAndMetadata cancelled() {
        return message(new BookingCancelled(BOOKING, SLOT, PLAYERS.getFirst(), NOW));
    }

    @PactVerifyProvider("a DoublesBookingRequested event of the Anthology saga")
    MessageAndMetadata requested() {
        return message(new DoublesBookingRequested(BOOKING, SLOT, PLAYERS.getFirst(), "anthology", NOW.plusSeconds(300),
                2400, Share.split(2400, PLAYERS), NOW));
    }

    @PactVerifyProvider("a DoublesBookingConfirmed event of the Fantasy Fiction saga")
    MessageAndMetadata confirmed() {
        return message(new DoublesBookingConfirmed(BOOKING, SLOT, PLAYERS.getFirst(), PLAYERS, "fantasy-fiction", NOW));
    }

    @PactVerifyProvider("a DoublesBookingFailed event of the Anthology saga")
    MessageAndMetadata failedAnthology() {
        return message(new DoublesBookingFailed(BOOKING, SLOT, PLAYERS.getFirst(), PLAYERS, "anthology",
                "PAYMENT_DECLINED", NOW));
    }

    @PactVerifyProvider("a DoublesBookingFailed event of the Fantasy Fiction saga")
    MessageAndMetadata failedFantasyFiction() {
        return message(new DoublesBookingFailed(BOOKING, SLOT, PLAYERS.getFirst(), PLAYERS, "fantasy-fiction",
                "HOLD_EXPIRED", NOW));
    }

    @PactVerifyProvider("a DoublesBookingCancelled event after rain")
    MessageAndMetadata cancelledAfterRain() {
        return message(new DoublesBookingCancelled(BOOKING, SLOT, PLAYERS.getFirst(), PLAYERS, "epic", "RAINED_OUT", NOW));
    }

    @PactVerifyProvider("a BookingRainedOut event")
    MessageAndMetadata rainedOut() {
        return message(new BookingRainedOut(BOOKING, SLOT, PLAYERS.getFirst(), PLAYERS, NOW));
    }

    @PactVerifyProvider("a BookingMovedIndoors event")
    MessageAndMetadata movedIndoors() {
        return message(new BookingMovedIndoors(BOOKING, new Slot(new CourtId("indoor-1"), SLOT.startsAt()),
                PLAYERS.getFirst(), PLAYERS, SLOT.court(), NOW));
    }

    private MessageAndMetadata message(BookingEvent event) {
        BookingOutboxEvent row = publisher.toOutboxEvent(event);
        return new MessageAndMetadata(row.getPayload().toString().getBytes(StandardCharsets.UTF_8),
                Map.of("eventType", row.getType()));
    }
}
