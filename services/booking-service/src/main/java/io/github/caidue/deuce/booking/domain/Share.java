package io.github.caidue.deuce.booking.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** One player's part of the court price. */
public record Share(PlayerId player, long amountCents) {

    public Share {
        Objects.requireNonNull(player, "player");
    }

    /** Splits the price evenly; the first player pays the cents that do not divide. */
    public static List<Share> split(long priceCents, List<PlayerId> players) {
        long each = priceCents / players.size();
        long remainder = priceCents % players.size();
        List<Share> shares = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            shares.add(new Share(players.get(i), each + (i == 0 ? remainder : 0)));
        }
        return List.copyOf(shares);
    }
}
