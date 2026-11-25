package io.github.caidue.deuce.player.adapter.in.rest;

import io.github.caidue.deuce.player.domain.QuotaRejection;

/** HTTP view of a rejected reservation (409). In the domain a rejection is a normal outcome, not an error. */
class QuotaRejectedException extends RuntimeException {

    final QuotaRejection rejection;

    QuotaRejectedException(QuotaRejection rejection) {
        super("Player %s may not book: %s".formatted(rejection.playerId(), rejection.reason()));
        this.rejection = rejection;
    }
}
