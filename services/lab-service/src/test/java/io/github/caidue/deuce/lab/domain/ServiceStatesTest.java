package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.caidue.deuce.lab.domain.ServiceStates.Charge;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServiceStatesTest {

    private static List<Charge> charges(String... statuses) {
        return java.util.stream.IntStream.range(0, statuses.length)
                .mapToObj(i -> new Charge("p" + i, statuses[i])).toList();
    }

    @Test
    void aConfirmedBookingIsPaidByEveryoneAndKeepsSlotAndQuota() {
        var states = new ServiceStates("CONFIRMED", charges("CAPTURED", "CAPTURED", "CAPTURED", "CAPTURED"), true, "BOOKED");
        assertThat(states.invariants(4)).allMatch(InvariantCheck::holds).hasSize(4);
    }

    @Test
    void aFailedBookingKeepsNoMoneyNoQuotaAndNoHold() {
        var clean = new ServiceStates("FAILED", charges("REFUNDED", "REFUNDED", "DECLINED"), false, "FREE");
        assertThat(clean.invariants(4)).allMatch(InvariantCheck::holds);

        var leaky = new ServiceStates("FAILED", charges("CAPTURED", "REFUNDED", "DECLINED"), true, "HELD");
        assertThat(leaky.invariants(4)).filteredOn(check -> !check.holds()).extracting(InvariantCheck::name)
                .containsExactly("no money kept for a failed booking", "no quota kept for a failed booking",
                        "no orphaned hold");
    }

    @Test
    void detectsDoubleCharges() {
        var states = new ServiceStates("CONFIRMED", List.of(new Charge("ana", "CAPTURED"), new Charge("ana", "CAPTURED"),
                new Charge("ben", "CAPTURED"), new Charge("carla", "CAPTURED")), true, "BOOKED");
        assertThat(states.invariants(4)).filteredOn(check -> !check.holds()).extracting(InvariantCheck::name)
                .containsExactly("no double charges", "every share is paid");
    }
}
