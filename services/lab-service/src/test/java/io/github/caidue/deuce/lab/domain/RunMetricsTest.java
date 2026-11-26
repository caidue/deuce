package io.github.caidue.deuce.lab.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RunMetricsTest {

    private static final UUID SAGA = UUID.randomUUID();
    private static final Instant T0 = Instant.parse("2026-11-26T10:00:00Z");

    private static SagaStep step(String service, String step, boolean compensation, long millis) {
        return new SagaStep(UUID.randomUUID(), SAGA, "anthology", service, step, compensation, false, null, null, null,
                T0.plusMillis(millis));
    }

    @Test
    void measuresLatencyAndHowLongTheServicesDisagreedAfterTheOutcome() {
        List<SagaStep> steps = List.of(
                step("booking-service", "HOLD_SLOT", false, 10),
                step("player-service", "RESERVE_QUOTA", false, 400),
                step("payment-service", "CHARGE_SHARE", false, 900),
                step("booking-service", "FAIL_BOOKING", true, 1500),
                step("payment-service", "REFUND_SHARE", true, 2100),
                step("player-service", "RELEASE_QUOTA", true, 2300));

        RunMetrics metrics = RunMetrics.of(T0, T0.plusMillis(1600), T0.plusMillis(2500), steps);

        assertThat(metrics).isEqualTo(new RunMetrics(1500, 800, 900, 6, 3, 3));
    }

    @Test
    void afterRainTheWindowStartsWhenTheBookingIsCancelled() {
        List<SagaStep> steps = List.of(
                step("booking-service", "HOLD_SLOT", false, 10),
                step("booking-service", "CONFIRM_BOOKING", false, 1000),
                step("booking-service", "RAIN_OUT", false, 3000),
                step("booking-service", "CANCEL_BOOKING", true, 9000),
                step("payment-service", "REFUND_SHARE", true, 9400),
                step("player-service", "RELEASE_QUOTA", true, 9600));

        RunMetrics metrics = RunMetrics.of(T0, T0.plusMillis(9100), T0.plusMillis(9700), steps);

        assertThat(metrics).isEqualTo(new RunMetrics(1000, 600, 600, 6, 3, 3));
    }

    @Test
    void withoutTelemetryTheLabsOwnObservationCounts() {
        RunMetrics metrics = RunMetrics.of(T0, T0.plusMillis(700), T0.plusMillis(700), List.of());
        assertThat(metrics).isEqualTo(new RunMetrics(700, 0, 0, 0, 0, 0));
    }
}
