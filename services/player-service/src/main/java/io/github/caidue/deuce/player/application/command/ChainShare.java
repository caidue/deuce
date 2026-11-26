package io.github.caidue.deuce.player.application.command;

/** One player's share, passed along the sync choreography to payment-service. */
public record ChainShare(String playerId, long amountCents) {}
