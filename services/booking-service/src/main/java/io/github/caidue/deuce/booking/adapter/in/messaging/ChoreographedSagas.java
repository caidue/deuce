package io.github.caidue.deuce.booking.adapter.in.messaging;

import java.util.Set;

/**
 * The saga types whose events this service's consumers act on: the choreographed async sagas (ADR 0012).
 * Orchestrated sagas call the participants directly, so their events are only published, not reacted to.
 */
final class ChoreographedSagas {

    private static final Set<String> TYPES = Set.of("anthology", "horror-story");

    private ChoreographedSagas() {}

    static boolean includes(String sagaType) {
        return TYPES.contains(sagaType);
    }
}
