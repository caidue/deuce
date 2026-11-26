package io.github.caidue.deuce.tournament.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.caidue.deuce.tournament.domain.EntryChange.Reason;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TournamentTest {

    private static final Instant NOW = Instant.parse("2030-05-01T10:00:00Z");
    private static final Instant CLOSE = NOW.plus(Duration.ofDays(7));
    private static final Instant START = NOW.plus(Duration.ofDays(10));

    private final Tournament cup = Tournament.announce(UUID.randomUUID(), "Club Cup", START, 2, CLOSE, NOW);

    @Test
    void theStrongestEntriesAreInTheDrawAndTheRestWaitInOrder() {
        enter("ana", 1500);
        enter("ben", 1200);
        Tournament.Admission carla = cup.enter(member("carla", 1100), NOW);
        Tournament.Admission dan = cup.enter(member("dan", 1100), NOW);

        assertThat(carla.changes()).containsExactly(change("carla", EntryStatus.WAITLISTED, 1, Reason.ENTERED));
        assertThat(dan.changes()).containsExactly(change("dan", EntryStatus.WAITLISTED, 2, Reason.ENTERED));
        assertThat(cup.entries().draw()).extracting(Entry::playerId).containsExactly("ana", "ben");
        assertThat(cup.entries().waitlist()).extracting(Entry::playerId).containsExactly("carla", "dan");
    }

    @Test
    void aStrongerEntrantMovesTheWeakestOfAFullDrawToTheWaitlist() {
        enter("ana", 1500);
        enter("ben", 1200);
        enter("carla", 1100);

        Tournament.Admission eva = cup.enter(member("eva", 1300), NOW);

        assertThat(eva.changes()).containsExactly(
                change("eva", EntryStatus.IN_DRAW, 2, Reason.ENTERED),
                change("ben", EntryStatus.WAITLISTED, 1, Reason.MOVED_TO_WAITLIST));
        assertThat(cup.entries().waitlist()).extracting(Entry::playerId).containsExactly("ben", "carla");
    }

    @Test
    void atEqualRatingWhoeverEnteredFirstRanksHigher() {
        enter("ana", 1200);
        Tournament.Admission ben = cup.enter(member("ben", 1200), NOW);
        Tournament.Admission carla = cup.enter(member("carla", 1200), NOW);

        assertThat(ben.changes()).containsExactly(change("ben", EntryStatus.IN_DRAW, 2, Reason.ENTERED));
        assertThat(carla.changes()).containsExactly(change("carla", EntryStatus.WAITLISTED, 1, Reason.ENTERED));
    }

    @Test
    void aWithdrawalFromTheDrawMovesTheFirstOnTheWaitlistUp() {
        enter("ana", 1500);
        enter("ben", 1200);
        enter("carla", 1100);
        enter("dan", 1000);

        List<EntryChange> changes = cup.withdraw("ana", CLOSE.plusSeconds(60));   // also after entries closed

        assertThat(changes).containsExactly(
                new EntryChange("ana", EntryStatus.WITHDRAWN, OptionalInt.empty(), Reason.WITHDRAWN),
                change("carla", EntryStatus.IN_DRAW, 2, Reason.MOVED_INTO_DRAW));
        assertThat(cup.entries().standingOf("dan")).contains(new Standing(EntryStatus.WAITLISTED, 1));
    }

    @Test
    void aWithdrawalFromTheWaitlistMovesNobodyIntoTheDraw() {
        enter("ana", 1500);
        enter("ben", 1200);
        enter("carla", 1100);

        assertThat(cup.withdraw("carla", NOW)).extracting(EntryChange::playerId).containsExactly("carla");
    }

    @Test
    void aPlayerWhoWithdrewMayEnterAgainButJoinsAtTheirRatingAndTheBackOfTheirTies() {
        enter("ana", 1200);
        enter("ben", 1200);
        cup.withdraw("ana", NOW);

        Tournament.Admission again = cup.enter(member("ana", 1200), NOW);

        assertThat(again.changes()).containsExactly(change("ana", EntryStatus.IN_DRAW, 2, Reason.ENTERED));
        assertThat(again.entry().sequence()).isEqualTo(3);
    }

    @Test
    void refusesWhatTheRulesDoNotAllow() {
        enter("ana", 1500);

        assertRefused(() -> cup.enter(new Entrant("guest", 2000, false), NOW), EntryRefused.Reason.NOT_A_MEMBER);
        assertRefused(() -> cup.enter(member("ana", 1500), NOW), EntryRefused.Reason.ALREADY_ENTERED);
        assertRefused(() -> cup.enter(member("late", 1500), CLOSE), EntryRefused.Reason.ENTRIES_CLOSED);
        assertRefused(() -> cup.withdraw("nobody", NOW), EntryRefused.Reason.NOT_ENTERED);
        assertRefused(() -> cup.withdraw("ana", START), EntryRefused.Reason.TOURNAMENT_STARTED);
    }

    @Test
    void anAnnouncementNeedsAFutureDeadlineBeforeTheStartAndAReasonableDraw() {
        assertThatThrownBy(() -> Tournament.announce(UUID.randomUUID(), "Cup", START, 1, CLOSE, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tournament.announce(UUID.randomUUID(), "Cup", START, 256, CLOSE, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tournament.announce(UUID.randomUUID(), "Cup", CLOSE, 8, START, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tournament.announce(UUID.randomUUID(), "Cup", START, 8, NOW, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tournament.announce(UUID.randomUUID(), " ", START, 8, CLOSE, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void enter(String player, int rating) {
        cup.enter(member(player, rating), NOW);
    }

    private static Entrant member(String player, int rating) {
        return new Entrant(player, rating, true);
    }

    private static EntryChange change(String player, EntryStatus status, int position, Reason reason) {
        return new EntryChange(player, status, OptionalInt.of(position), reason);
    }

    private static void assertRefused(Runnable action, EntryRefused.Reason reason) {
        assertThatThrownBy(action::run).isInstanceOfSatisfying(EntryRefused.class,
                refused -> assertThat(refused.reason()).isEqualTo(reason));
    }
}
