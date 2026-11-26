package io.github.caidue.deuce.lab.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** The invariants of a tournament run (ADR 0017, ADR 0019), checked against the entry list tournament-service shows. */
public final class EntryListCheck {

    /** One entry on the list: the player and the rating they entered with. */
    public record Entry(String playerId, int rating) {

        public Entry {
            Objects.requireNonNull(playerId, "playerId");
        }
    }

    private EntryListCheck() {}

    /** The draw is exactly the strongest entrants (ratings in this run never tie). */
    public static InvariantCheck strongestInTheDraw(Map<String, Integer> ratings, List<Entry> draw, int drawSize) {
        Set<String> strongest = new HashSet<>(ratings.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(drawSize).map(Map.Entry::getKey)
                .toList());
        Set<String> inDraw = new HashSet<>(draw.stream().map(Entry::playerId).toList());
        return new InvariantCheck("the best ratings are in the draw", strongest.equals(inDraw),
                "draw %d of %d, lowest rating in it %s".formatted(draw.size(), drawSize,
                        draw.stream().map(Entry::rating).min(Comparator.naturalOrder()).map(String::valueOf).orElse("-")));
    }

    /** Draw and waitlist each run from the highest rating down, and nobody is on the list twice or missing. */
    public static InvariantCheck rankedOnce(Map<String, Integer> ratings, List<Entry> draw, List<Entry> waitlist) {
        List<Entry> all = new ArrayList<>(draw);
        all.addAll(waitlist);
        boolean ordered = true;
        for (int i = 1; i < all.size(); i++) {
            ordered &= all.get(i - 1).rating() >= all.get(i).rating();
        }
        Set<String> ids = new HashSet<>(all.stream().map(Entry::playerId).toList());
        boolean once = ids.size() == all.size() && ids.equals(ratings.keySet());
        return new InvariantCheck("every entrant has one place, in rating order", ordered && once,
                "%d entries, %d entrants%s".formatted(all.size(), ratings.size(), ordered ? "" : ", out of order"));
    }

    /** After a withdrawal from the draw, whoever waited first is in the draw, and the waitlist is one shorter. */
    public static InvariantCheck firstWaitingMovedUp(List<Entry> waitlistBefore, List<Entry> drawAfter,
                                                     List<Entry> waitlistAfter, String withdrawn) {
        String first = waitlistBefore.isEmpty() ? null : waitlistBefore.getFirst().playerId();
        boolean movedUp = first != null && drawAfter.stream().anyMatch(e -> e.playerId().equals(first));
        boolean gone = drawAfter.stream().noneMatch(e -> e.playerId().equals(withdrawn))
                && waitlistAfter.stream().noneMatch(e -> e.playerId().equals(withdrawn));
        return new InvariantCheck("a withdrawal moves the first on the waitlist up",
                movedUp && gone && waitlistAfter.size() == waitlistBefore.size() - 1,
                first == null ? "nobody was waiting" : first + (movedUp ? " moved into the draw" : " is still waiting"));
    }
}
