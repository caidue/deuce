package io.github.caidue.deuce.player.application.command.port;

import io.github.caidue.deuce.player.domain.Membership;
import io.github.caidue.deuce.player.domain.Player;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;

public interface PlayerRepository {

    /**
     * Loads the known players among the ids with their open bookings at {@code now}, and locks them until the
     * transaction ends, so two bookings cannot both take a player's last quota.
     */
    Map<String, Player> lockForQuota(Collection<String> playerIds, Instant now);

    void register(String playerId, String name, Membership membership);
}
