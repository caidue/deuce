package io.github.caidue.deuce.booking.adapter.out.telemetry;

import io.github.caidue.deuce.lib.sagatelemetry.SagaStep;
import io.github.caidue.deuce.lib.sagatelemetry.SagaTelemetry;
import io.github.caidue.deuce.booking.application.command.port.SagaStepLog;
import jakarta.enterprise.context.ApplicationScoped;

/** Hands saga steps to libs/saga-telemetry, which sends them to lab.saga-steps after the commit (ADR 0011). */
@ApplicationScoped
class LabSagaStepLog implements SagaStepLog {

    private final SagaTelemetry telemetry;

    LabSagaStepLog(SagaTelemetry telemetry) {
        this.telemetry = telemetry;
    }

    @Override
    public void record(Report report) {
        SagaStep step = SagaStep.of(report.sagaId(), SagaStep.Step.valueOf(report.step().name()), report.at())
                .withSagaType(report.sagaType())
                .forPlayer(report.playerId(), report.amountCents());
        telemetry.record(report.rejected() ? step.rejected(report.reason()) : step.because(report.reason()));
    }
}
