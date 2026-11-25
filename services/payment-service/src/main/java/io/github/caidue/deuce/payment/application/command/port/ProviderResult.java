package io.github.caidue.deuce.payment.application.command.port;

/** Answer of the payment provider: approved with a reference for refunds, or declined. */
public record ProviderResult(boolean approved, String reference) {

    public static ProviderResult approved(String reference) {
        return new ProviderResult(true, reference);
    }

    public static ProviderResult declined() {
        return new ProviderResult(false, null);
    }
}
