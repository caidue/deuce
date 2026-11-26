package io.github.caidue.deuce.player.application.command;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ContinueChainCommand(UUID bookingId, String sagaType, List<String> playerIds, Instant slotEndsAt,
                                   List<ChainShare> shares) {}
