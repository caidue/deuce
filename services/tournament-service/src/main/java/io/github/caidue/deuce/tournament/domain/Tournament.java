package io.github.caidue.deuce.tournament.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * A club tournament and its entry list (ADR 0017). Members enter until entries close and withdraw until it starts.
 * A stronger entrant can move the weakest player of a full draw to the waitlist; a withdrawal from the draw moves
 * the first on the waitlist up.
 */
public final class Tournament {

    public static final int MAX_DRAW = 128;

    private final UUID id;
    private final String name;
    private final Instant startsAt;
    private final int drawSize;
    private final Instant entriesCloseAt;
    private long nextSequence;
    private EntryList entries;

    private Tournament(UUID id, String name, Instant startsAt, int drawSize, Instant entriesCloseAt, long nextSequence,
                       Collection<Entry> entries) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.startsAt = Objects.requireNonNull(startsAt, "startsAt");
        this.drawSize = drawSize;
        this.entriesCloseAt = Objects.requireNonNull(entriesCloseAt, "entriesCloseAt");
        this.nextSequence = nextSequence;
        this.entries = new EntryList(drawSize, entries);
    }

    /** A new tournament with an empty entry list. */
    public static Tournament announce(UUID id, String name, Instant startsAt, int drawSize, Instant entriesCloseAt,
                                      Instant now) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("a tournament needs a name");
        }
        if (drawSize < 2 || drawSize > MAX_DRAW) {
            throw new IllegalArgumentException("the draw has 2 to " + MAX_DRAW + " places");
        }
        if (entriesCloseAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("entries close before the tournament starts");
        }
        if (!entriesCloseAt.isAfter(now)) {
            throw new IllegalArgumentException("entries must close in the future");
        }
        return new Tournament(id, name.strip(), startsAt, drawSize, entriesCloseAt, 1, List.of());
    }

    public static Tournament restore(UUID id, String name, Instant startsAt, int drawSize, Instant entriesCloseAt,
                                     long nextSequence, Collection<Entry> activeEntries) {
        return new Tournament(id, name, startsAt, drawSize, entriesCloseAt, nextSequence, activeEntries);
    }

    /** The entrant goes onto the list; the result names everyone whose status changed. */
    public Admission enter(Entrant entrant, Instant now) {
        if (!entrant.member()) {
            throw new EntryRefused(EntryRefused.Reason.NOT_A_MEMBER, entrant.playerId() + " is not a member");
        }
        if (!now.isBefore(entriesCloseAt)) {
            throw new EntryRefused(EntryRefused.Reason.ENTRIES_CLOSED, "entries for " + name + " closed at " + entriesCloseAt);
        }
        if (entries.entryOf(entrant.playerId()).isPresent()) {
            throw new EntryRefused(EntryRefused.Reason.ALREADY_ENTERED, entrant.playerId() + " has entered " + name);
        }
        Entry entry = new Entry(entrant.playerId(), entrant.rating(), nextSequence++);
        EntryList before = entries;
        entries = before.with(entry);
        List<EntryChange> changes = new ArrayList<>();
        changes.add(EntryChange.of(entry.playerId(), standing(entry.playerId()), EntryChange.Reason.ENTERED));
        for (Entry pushedOut : before.draw()) {
            if (!entries.inDraw(pushedOut.playerId())) {
                changes.add(EntryChange.of(pushedOut.playerId(), standing(pushedOut.playerId()),
                        EntryChange.Reason.MOVED_TO_WAITLIST));
            }
        }
        return new Admission(entry, List.copyOf(changes));
    }

    /** The player leaves the list; whoever moves up into the draw is among the changes. */
    public List<EntryChange> withdraw(String playerId, Instant now) {
        if (!now.isBefore(startsAt)) {
            throw new EntryRefused(EntryRefused.Reason.TOURNAMENT_STARTED, name + " started at " + startsAt);
        }
        if (entries.entryOf(playerId).isEmpty()) {
            throw new EntryRefused(EntryRefused.Reason.NOT_ENTERED, playerId + " has not entered " + name);
        }
        EntryList before = entries;
        entries = before.without(playerId);
        List<EntryChange> changes = new ArrayList<>();
        changes.add(new EntryChange(playerId, EntryStatus.WITHDRAWN, OptionalInt.empty(), EntryChange.Reason.WITHDRAWN));
        for (Entry movedUp : entries.draw()) {
            if (!before.inDraw(movedUp.playerId())) {
                changes.add(EntryChange.of(movedUp.playerId(), standing(movedUp.playerId()), EntryChange.Reason.MOVED_INTO_DRAW));
            }
        }
        return List.copyOf(changes);
    }

    private Standing standing(String playerId) {
        return entries.standingOf(playerId).orElseThrow();
    }

    public UUID id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Instant startsAt() {
        return startsAt;
    }

    public int drawSize() {
        return drawSize;
    }

    public Instant entriesCloseAt() {
        return entriesCloseAt;
    }

    public long nextSequence() {
        return nextSequence;
    }

    public EntryList entries() {
        return entries;
    }

    /** The new entry and everyone whose status changed with it. */
    public record Admission(Entry entry, List<EntryChange> changes) {}
}
