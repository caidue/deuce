package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RunTest {

    private static final Instant NOW = Instant.parse("2026-11-26T10:00:00Z");

    @Test
    void goesFromQueuedThroughRunningToFinished() {
        Run run = Run.queue(UUID.randomUUID(), Scenario.PAYMENT_DECLINED, "epic", NOW);
        UUID booking = UUID.randomUUID();
        run.start(booking, NOW.plusSeconds(1));
        run.finish("FAILED", "PAYMENT_DECLINED", List.of(new InvariantCheck("no orphaned hold", true, "slot FREE")),
                new RunMetrics(800, 0, 50, 9, 4, 3), NOW.plusSeconds(2));

        assertThat(run.status()).isEqualTo(Run.Status.FINISHED);
        assertThat(run.bookingId()).isEqualTo(booking);
        assertThat(run.invariantsHold()).isTrue();
        run.abort("too late", NOW.plusSeconds(3));
        assertThat(run.status()).as("a finished run stays finished").isEqualTo(Run.Status.FINISHED);
    }

    @Test
    void recordsOnlyItsScenariosNetworkFault() {
        Run run = Run.queue(UUID.randomUUID(), Scenario.BANK_UNREACHABLE, "epic", NOW);
        NetworkFault cut = Scenario.BANK_UNREACHABLE.networkFault().orElseThrow();
        run.recordFault(new FaultWindow(cut, NOW, NOW.plusSeconds(4)));
        assertThat(run.faultWindow().endedAt()).isEqualTo(NOW.plusSeconds(4));

        Run plain = Run.queue(UUID.randomUUID(), Scenario.EVERYONE_PAYS, "epic", NOW);
        assertThatThrownBy(() -> plain.recordFault(new FaultWindow(cut, NOW, NOW)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void knowsOnlyImplementedSagaTypes() {
        assertThatThrownBy(() -> Run.queue(UUID.randomUUID(), Scenario.EVERYONE_PAYS, "time-machine", NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void scenariosNameTheDeclinedPlayer() {
        assertThat(Scenario.PAYMENT_DECLINED.declined(List.of("a", "b", "c", "d"))).containsExactly("c");
        assertThat(Scenario.EVERYONE_PAYS.declined(List.of("a", "b", "c", "d"))).isEmpty();
    }
}
