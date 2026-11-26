package io.github.caidue.deuce.player.application.command.port;

import io.github.caidue.deuce.player.domain.Membership;
import io.github.caidue.deuce.player.domain.Player;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.OptionalInt;

public interface PlayerRepository {

    /**
     * Loads the known players among the ids with their open bookings at {@code now}, and locks them until the
     * transaction ends, so two bookings cannot both take a player's last quota.
     */
    Map<String, Player> lockForQuota(Collection<String> playerIds, Instant now);

    /** Registers or updates a player. Without a rating a new player starts at {@link #DEFAULT_RATING}, an existing one keeps theirs. */
    void register(String playerId, String name, Membership membership, OptionalInt rating);

    int DEFAULT_RATING = 1000;
}
