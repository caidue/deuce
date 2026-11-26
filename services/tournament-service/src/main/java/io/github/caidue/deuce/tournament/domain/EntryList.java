package io.github.caidue.deuce.tournament.domain;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The ranked entries of a tournament (ADR 0017): higher rating first, and at equal rating whoever entered first.
 * The first {@code drawSize} are in the draw; the rest wait in that order.
 */
public final class EntryList {

    public static final Comparator<Entry> RANKING =
            Comparator.comparingInt(Entry::rating).reversed().thenComparingLong(Entry::sequence);

    private final int drawSize;
    private final List<Entry> ranked;

    public EntryList(int drawSize, Collection<Entry> entries) {
        if (drawSize < 1) {
            throw new IllegalArgumentException("a draw needs at least one place");
        }
        this.drawSize = drawSize;
        this.ranked = entries.stream().sorted(RANKING).toList();
        if (ranked.stream().map(Entry::playerId).distinct().count() != ranked.size()) {
            throw new IllegalArgumentException("a player is on the list at most once");
        }
    }

    public int drawSize() {
        return drawSize;
    }

    /** Every entry, best first. */
    public List<Entry> ranked() {
        return ranked;
    }

    public List<Entry> draw() {
        return ranked.subList(0, Math.min(drawSize, ranked.size()));
    }

    public List<Entry> waitlist() {
        return ranked.size() <= drawSize ? List.of() : ranked.subList(drawSize, ranked.size());
    }

    public Optional<Entry> entryOf(String playerId) {
        return ranked.stream().filter(entry -> entry.playerId().equals(playerId)).findFirst();
    }

    public Optional<Standing> standingOf(String playerId) {
        return IntStream.range(0, ranked.size())
                .filter(i -> ranked.get(i).playerId().equals(playerId))
                .mapToObj(i -> i < drawSize
                        ? new Standing(EntryStatus.IN_DRAW, i + 1)
                        : new Standing(EntryStatus.WAITLISTED, i - drawSize + 1))
                .findFirst();
    }

    EntryList with(Entry entry) {
        return new EntryList(drawSize, Stream.concat(ranked.stream(), Stream.of(entry)).toList());
    }

    EntryList without(String playerId) {
        return new EntryList(drawSize, ranked.stream().filter(entry -> !entry.playerId().equals(playerId)).toList());
    }

    boolean inDraw(String playerId) {
        return draw().stream().anyMatch(entry -> entry.playerId().equals(playerId));
    }
}
