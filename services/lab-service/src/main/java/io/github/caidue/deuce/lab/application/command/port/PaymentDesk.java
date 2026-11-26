package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.ServiceStates;
import java.util.List;
import java.util.UUID;

/** payment-service: its simulated provider's faults and the charges of a booking. */
public interface PaymentDesk {

    /** Replaces all faults: declined players, provider delay, and payees the provider cannot reach (ADR 0019). */
    void setFaults(List<String> declinedPlayers, int delayMillis, List<String> unreachablePayees);

    default void setFaults(List<String> declinedPlayers, int delayMillis) {
        setFaults(declinedPlayers, delayMillis, List.of());
    }

    /** What the provider captured for the booking and still holds (not refunded). */
    long capturedCents(UUID bookingId);

    /** What was paid out for the reference, e.g. a lesson (ADR 0018), and not taken back (ADR 0021). */
    long paidOutCents(UUID reference);

    List<ServiceStates.Charge> charges(UUID bookingId);
}
