package io.github.caidue.deuce.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.caidue.deuce.booking.domain.BookingEvent.BookingCancelled;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.BookingHeld;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class BookingTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:15:00Z");
    private static final Slot SLOT = new Slot(new CourtId("clay-1"), Instant.parse("2026-11-26T09:00:00Z"));
    private static final PlayerId PLAYER = new PlayerId("ana");

    private static Booking held() {
        return Booking.hold(BookingId.newId(), SLOT, PLAYER, NOW.plus(Duration.ofMinutes(5)), NOW);
    }

    @Test
    void holdRecordsBookingHeld() {
        Booking booking = held();

        assertThat(booking.status()).isEqualTo(BookingStatus.HELD);
        assertThat(booking.pullEvents()).singleElement().isInstanceOf(BookingHeld.class);
        assertThat(booking.pullEvents()).as("events are pulled once").isEmpty();
    }

    @Test
    void confirmBeforeExpiry() {
        Booking booking = held();
        booking.pullEvents();

        booking.confirm(NOW.plus(Duration.ofMinutes(4)));

        assertThat(booking.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.pullEvents()).singleElement().isInstanceOf(BookingConfirmed.class);
    }

    @Test
    void confirmAfterExpiryIsRejected() {
        Booking booking = held();

        assertThatThrownBy(() -> booking.confirm(NOW.plus(Duration.ofMinutes(5))))
                .isInstanceOfSatisfying(BookingRejectedException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.HOLD_EXPIRED));
    }

    @Test
    void confirmTwiceIsRejected() {
        Booking booking = held();
        booking.confirm(NOW);

        assertThatThrownBy(() -> booking.confirm(NOW))
                .isInstanceOfSatisfying(BookingRejectedException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.INVALID_STATE));
    }

    @Test
    void cancelHeldOrConfirmed() {
        Booking booking = held();
        booking.confirm(NOW);
        booking.pullEvents();

        booking.cancel(NOW);

        assertThat(booking.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.pullEvents()).singleElement().isInstanceOf(BookingCancelled.class);
        assertThatThrownBy(() -> booking.cancel(NOW)).isInstanceOf(BookingRejectedException.class);
    }

    @Test
    void slotsInThePastCannotBeHeld() {
        assertThatThrownBy(() -> Booking.hold(BookingId.newId(), SLOT, PLAYER, SLOT.startsAt().plusSeconds(300),
                        SLOT.startsAt()))
                .isInstanceOfSatisfying(BookingRejectedException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.SLOT_IN_PAST));
    }

    @Test
    void slotsStartOnTheFullHour() {
        assertThatThrownBy(() -> new Slot(new CourtId("clay-1"), Instant.parse("2026-11-26T09:30:00Z")))
                .isInstanceOfSatisfying(BookingRejectedException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.NOT_ON_FULL_HOUR));
    }
}
