package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.lab.domain.EntryListCheck.Entry;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EntryListCheckTest {

    private static final Map<String, Integer> RATINGS = Map.of("ana", 1500, "ben", 1400, "carla", 1300, "dan", 1200);

    @Test
    void theStrongestAreInTheDrawInRatingOrder() {
        List<Entry> draw = List.of(new Entry("ana", 1500), new Entry("ben", 1400));
        List<Entry> waitlist = List.of(new Entry("carla", 1300), new Entry("dan", 1200));

        assertThat(EntryListCheck.strongestInTheDraw(RATINGS, draw, 2).holds()).isTrue();
        assertThat(EntryListCheck.rankedOnce(RATINGS, draw, waitlist).holds()).isTrue();
        assertThat(EntryListCheck.strongestInTheDraw(RATINGS, List.of(new Entry("ana", 1500), new Entry("carla", 1300)), 2)
                .holds()).isFalse();
        assertThat(EntryListCheck.rankedOnce(RATINGS, draw, List.of(new Entry("dan", 1200), new Entry("carla", 1300)))
                .holds()).as("out of order").isFalse();
    }

    @Test
    void aWithdrawalMovesTheFirstWaitingPlayerUp() {
        List<Entry> waitlistBefore = List.of(new Entry("carla", 1300), new Entry("dan", 1200));

        assertThat(EntryListCheck.firstWaitingMovedUp(waitlistBefore,
                List.of(new Entry("ben", 1400), new Entry("carla", 1300)), List.of(new Entry("dan", 1200)), "ana").holds())
                .isTrue();
        assertThat(EntryListCheck.firstWaitingMovedUp(waitlistBefore,
                List.of(new Entry("ben", 1400), new Entry("dan", 1200)), List.of(new Entry("carla", 1300)), "ana").holds())
                .isFalse();
    }
}
