package io.github.caidue.deuce.lab.application.command.port;

import io.github.caidue.deuce.lab.domain.ServiceStates;
import java.util.List;
import java.util.UUID;

/** payment-service: its simulated provider's faults and the charges of a booking. */
public interface PaymentDesk {

    void setFaults(List<String> declinedPlayers, int delayMillis);

    List<ServiceStates.Charge> charges(UUID bookingId);
}
