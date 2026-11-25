package io.github.caidue.deuce.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingConfirmed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingFailed;
import io.github.caidue.deuce.booking.domain.BookingEvent.DoublesBookingRequested;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class DoublesBookingTest {

    private static final Instant NOW = Instant.parse("2026-11-25T10:15:00Z");
    private static final Slot SLOT = new Slot(new CourtId("clay-1"), Instant.parse("2026-11-26T09:00:00Z"));
    private static final List<PlayerId> PLAYERS =
            List.of(new PlayerId("ana"), new PlayerId("ben"), new PlayerId("carla"), new PlayerId("dan"));

    private static Booking held(long priceCents) {
        return Booking.holdDoubles(BookingId.newId(), SLOT, PLAYERS, priceCents, "anthology",
                NOW.plus(Duration.ofMinutes(5)), NOW);
    }

    @Test
    void splitsThePriceIntoFourShares() {
        assertThat(held(2400).shares()).extracting(Share::amountCents).containsExactly(600L, 600L, 600L, 600L);
        assertThat(held(2403).shares()).extracting(Share::amountCents).containsExactly(603L, 600L, 600L, 600L);
    }

    @Test
    void needsFourDifferentPlayers() {
        assertThatThrownBy(() -> Booking.holdDoubles(BookingId.newId(), SLOT, PLAYERS.subList(0, 3), 2400, "epic",
                NOW.plusSeconds(60), NOW))
                .isInstanceOfSatisfying(BookingRejectedException.class,
                        e -> assertThat(e.reason()).isEqualTo(Reason.INVALID_PLAYERS));
        assertThatThrownBy(() -> Booking.holdDoubles(BookingId.newId(), SLOT,
                List.of(PLAYERS.get(0), PLAYERS.get(0), PLAYERS.get(1), PLAYERS.get(2)), 2400, "epic",
                NOW.plusSeconds(60), NOW))
                .isInstanceOf(BookingRejectedException.class);
    }

    @Test
    void requestsParticipantsWithShares() {
        Booking booking = held(2400);

        booking.requestParticipants(NOW);

        assertThat(booking.pullEvents()).singleElement().isInstanceOfSatisfying(DoublesBookingRequested.class,
                event -> assertThat(event.shares()).hasSize(4));
    }

    @Test
    void confirmsOrFailsOnce() {
        Booking confirmed = held(2400);
        confirmed.confirm(NOW);
        assertThat(confirmed.pullEvents()).singleElement().isInstanceOf(DoublesBookingConfirmed.class);
        assertThatThrownBy(() -> confirmed.fail("PAYMENT_DECLINED", NOW)).isInstanceOf(BookingRejectedException.class);

        Booking failed = held(2400);
        failed.fail("PAYMENT_DECLINED", NOW);
        failed.fail("PAYMENT_DECLINED", NOW);
        assertThat(failed.status()).isEqualTo(BookingStatus.FAILED);
        assertThat(failed.failureReason()).isEqualTo("PAYMENT_DECLINED");
        assertThat(failed.pullEvents()).singleElement().isInstanceOf(DoublesBookingFailed.class);
    }

    @Test
    void doublesBookingsAreNotCancelledLikeSingleOnes() {
        assertThatThrownBy(() -> held(2400).cancel(NOW)).isInstanceOf(BookingRejectedException.class);
    }
}
