package io.github.caidue.deuce.payment.domain;

/** A technical failure of the provider, not an answer: the payout did not happen and may be retried. */
public class PayeeUnreachable extends RuntimeException {

    public PayeeUnreachable(String payee) {
        super("The provider cannot reach " + payee + " right now");
    }
}
