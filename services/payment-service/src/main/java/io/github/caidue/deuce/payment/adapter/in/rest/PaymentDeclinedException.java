package io.github.caidue.deuce.payment.adapter.in.rest;

/** HTTP view of a declined charge (402). For the domain a decline is a normal outcome. */
class PaymentDeclinedException extends RuntimeException {

    PaymentDeclinedException(String playerId) {
        super("The payment provider declined the charge for player " + playerId);
    }
}
