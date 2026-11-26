package io.github.caidue.deuce.lab.domain;

import java.util.List;

/**
 * What the participants say about one booking, read from their APIs after the saga ended.
 *
 * @param bookingStatus CONFIRMED, FAILED or CANCELLED (after rain); a cancelled booking must leave what a failed one leaves
 * @param charges       payment-service's charges of the booking
 * @param quotaReserved whether player-service still holds quota for the booking
 * @param slotStatus    FREE, HELD or BOOKED in booking-service's availability
 */
public record ServiceStates(String bookingStatus, List<Charge> charges, boolean quotaReserved, String slotStatus) {

    public record Charge(String playerId, String status) {}

    public ServiceStates {
        charges = List.copyOf(charges);
    }

    /**
     * The invariants of context/domain/doubles-split-payment.md: no double charges; a confirmed booking is paid by
     * everyone and keeps its slot and quota; a failed or cancelled booking keeps no money, no quota and no hold.
     */
    public List<InvariantCheck> invariants(int players) {
        long captured = charges.stream().filter(c -> "CAPTURED".equals(c.status())).count();
        long playersCharged = charges.stream().filter(c -> "CAPTURED".equals(c.status()))
                .map(Charge::playerId).distinct().count();
        InvariantCheck noDoubleCharges = new InvariantCheck("no double charges", captured == playersCharged,
                "%d captured charges for %d players".formatted(captured, playersCharged));
        if ("CONFIRMED".equals(bookingStatus)) {
            return List.of(noDoubleCharges,
                    new InvariantCheck("every share is paid", playersCharged == players,
                            "%d of %d players charged".formatted(playersCharged, players)),
                    new InvariantCheck("the slot is booked", "BOOKED".equals(slotStatus), "slot " + slotStatus),
                    new InvariantCheck("the quota is reserved", quotaReserved, quotaReserved ? "reserved" : "released"));
        }
        return List.of(noDoubleCharges,
                new InvariantCheck("no money kept for a failed booking", captured == 0,
                        "%d charges still captured".formatted(captured)),
                new InvariantCheck("no quota kept for a failed booking", !quotaReserved,
                        quotaReserved ? "still reserved" : "released"),
                new InvariantCheck("no orphaned hold", "FREE".equals(slotStatus), "slot " + slotStatus));
    }
}
