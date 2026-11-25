package io.github.caidue.deuce.player.application.command;

import io.github.caidue.deuce.player.domain.Membership;

public record RegisterPlayerCommand(String playerId, String name, Membership membership) {}
