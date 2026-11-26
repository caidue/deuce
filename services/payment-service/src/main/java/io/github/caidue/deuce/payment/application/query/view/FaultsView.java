package io.github.caidue.deuce.payment.application.query.view;

import java.util.Set;

public record FaultsView(Set<String> declinedPlayers, long delayMillis, Set<String> unreachablePayees) {}
