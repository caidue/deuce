package io.github.caidue.deuce.coaching.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LessonTest {

    private static final Instant NOW = Instant.parse("2030-05-01T10:00:00Z");
    private static final Coach MILA = new Coach("mila", "Mila", 6000, 1500);

    @Test
    void thePayoutsAddUpToThePrice() {
        Lesson lesson = lesson();

        assertThat(lesson.payouts()).containsExactly(new PayoutDue("coach:mila", 4500), new PayoutDue("club", 1500));
        assertThat(lesson.payouts().stream().mapToLong(PayoutDue::amountCents).sum()).isEqualTo(lesson.priceCents());
    }

    @Test
    void pastThePivotALessonCannotFail() {
        Lesson lesson = lesson();
        lesson.courtHeld(UUID.randomUUID());
        lesson.booked();
        lesson.booked();   // retried step

        assertThatThrownBy(() -> lesson.failed("PAYMENT_DECLINED")).isInstanceOf(IllegalStateException.class);
        lesson.settled();
        lesson.settled();
        assertThat(lesson.status()).isEqualTo(LessonStatus.SETTLED);
    }

    @Test
    void failingTwiceKeepsTheFirstReason() {
        Lesson lesson = lesson();
        lesson.failed("SLOT_BOOKED");
        lesson.failed("SOMETHING_ELSE");

        assertThat(lesson.failureReason()).isEqualTo("SLOT_BOOKED");
    }

    @Test
    void aCoachKeepsTheCourtFeeBelowThePrice() {
        assertThatThrownBy(() -> new Coach("x", "X", 1500, 1500)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Lesson.request(UUID.randomUUID(), MILA, "ana", "clay-1", NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Lesson lesson() {
        return Lesson.request(UUID.randomUUID(), MILA, "ana", "clay-1", NOW.plusSeconds(86_400), NOW);
    }

    @Test
    void theCourtBookingIsNamedAfterTheLessonSoARetriedHoldFindsItsOwn() {
        Lesson lesson = lesson();

        assertThat(lesson.courtBookingId()).isEqualTo(Lesson.restore(lesson.id(), "tomas", "ben", "clay-2",
                lesson.startsAt(), 4800, 1500, LessonStatus.PENDING, null, null).courtBookingId());
        assertThat(lesson.courtBookingId()).isNotEqualTo(lesson().courtBookingId()).isNotEqualTo(lesson.id());
    }

    @Test
    void aSettledLessonCanBeCancelledUntil24HoursBeforeItStarts() {
        Lesson lesson = settled(NOW.plus(Duration.ofHours(25)));

        assertThat(lesson.cancel(NOW)).isTrue();
        assertThat(lesson.cancel(NOW)).as("cancelling again").isFalse();
        assertThat(lesson.status()).isEqualTo(LessonStatus.CANCELLED);
        assertThat(lesson.cancelledAt()).isEqualTo(NOW);
        lesson.refunded();
        lesson.refunded();
        assertThat(lesson.status()).isEqualTo(LessonStatus.REFUNDED);
    }

    @Test
    void aCancellationIsRefusedTooLateOrBeforeTheMoneyIsWhereItBelongs() {
        assertThatThrownBy(() -> settled(NOW.plus(Duration.ofHours(23))).cancel(NOW))
                .isInstanceOfSatisfying(LessonRefused.class,
                        r -> assertThat(r.reason()).isEqualTo(LessonRefused.Reason.CANCELLATION_TOO_LATE));
        Lesson booked = lesson();
        booked.booked();
        assertThatThrownBy(() -> booked.cancel(NOW)).isInstanceOfSatisfying(LessonRefused.class,
                r -> assertThat(r.reason()).isEqualTo(LessonRefused.Reason.LESSON_NOT_SETTLED));
    }

    private static Lesson settled(Instant startsAt) {
        Lesson lesson = Lesson.request(UUID.randomUUID(), MILA, "ana", "clay-1", startsAt, NOW);
        lesson.booked();
        lesson.settled();
        return lesson;
    }
}
