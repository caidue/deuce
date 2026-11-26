package io.github.caidue.deuce.tournament.application.query.view;

import java.util.List;
import java.util.stream.IntStream;

public record EntryListView(TournamentView tournament, List<EntryView> draw, List<EntryView> waitlist) {

    /** Splits a ranked list (best first) into draw and waitlist. */
    public static EntryListView of(TournamentView tournament, List<RankedEntryView> ranked) {
        List<EntryView> entries = IntStream.range(0, ranked.size())
                .mapToObj(i -> EntryView.ranked(ranked.get(i).playerId(), ranked.get(i).rating(), i + 1,
                        tournament.drawSize()))
                .toList();
        int split = Math.min(tournament.drawSize(), entries.size());
        return new EntryListView(tournament, entries.subList(0, split), entries.subList(split, entries.size()));
    }
}
