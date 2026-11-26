package io.github.caidue.deuce.payment.domain;

/** A business answer: there is no payout to take back for this reference and payee. */
public class NotPaidOut extends RuntimeException {

    public NotPaidOut(Object reference, String payee) {
        super("Nothing was paid out to " + payee + " for " + reference);
    }
}
