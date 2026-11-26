package io.github.caidue.deuce.payment.application.command;

import java.util.Set;

public record SetProviderFaultsCommand(Set<String> declinedPlayers, long delayMillis, Set<String> unreachablePayees) {}
