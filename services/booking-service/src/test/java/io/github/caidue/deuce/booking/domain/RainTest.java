package io.github.caidue.deuce.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.caidue.deuce.booking.domain.BookingEvent.BookingMovedIndoors;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingRainedOut;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingCancelled;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RainTest {

    private static final Instant NOW = Instant.parse("2026-11-27T10:00:00Z");
    private static final Slot CLAY = new Slot(new CourtId("clay-1"), Instant.parse("2026-12-01T09:00:00Z"));

    private static Booking confirmed() {
        return Booking.restore(BookingId.newId(), CLAY, Booking.Kind.DOUBLES,
                List.of(new PlayerId("ana"), new PlayerId("ben"), new PlayerId("carla"), new PlayerId("dan")), 2400,
                "epic", BookingStatus.CONFIRMED, null, NOW, 1);
    }

    @Test
    void aRainedOutBookingMovesIndoorsAtTheSameTime() {
        Booking booking = confirmed();
        booking.rainOut(NOW);
        booking.moveTo(new CourtId("indoor-1"), NOW.plusSeconds(2));

        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.slot()).isEqualTo(new Slot(new CourtId("indoor-1"), CLAY.startsAt()));
        assertThat(booking.pullEvents()).hasExactlyElementsOfTypes(BookingRainedOut.class, BookingMovedIndoors.class);
    }

    @Test
    void withoutAnIndoorCourtItIsCancelledAndCompensated() {
        Booking booking = confirmed();
        booking.rainOut(NOW);
        booking.cancelRainedOut(NOW.plusSeconds(600));

        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.failureReason()).isEqualTo("RAINED_OUT");
        assertThat(booking.pullEvents()).last().isInstanceOfSatisfying(DoublesBookingCancelled.class,
                cancelled -> assertThat(cancelled.players()).hasSize(4));
    }

    @Test
    void onlyConfirmedBookingsAreRainedOut() {
        Booking booking = confirmed();
        booking.rainOut(NOW);
        assertThatThrownBy(() -> booking.rainOut(NOW)).isInstanceOf(BookingRejectedException.class);
    }
}
