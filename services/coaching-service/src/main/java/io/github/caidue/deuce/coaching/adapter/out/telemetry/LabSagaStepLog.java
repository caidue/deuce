package io.github.caidue.deuce.coaching.adapter.out.telemetry;

import io.github.caidue.deuce.coaching.application.command.port.SagaStepLog;
import io.github.caidue.deuce.lib.sagatelemetry.SagaStep;
import io.github.caidue.deuce.lib.sagatelemetry.SagaTelemetry;
import jakarta.enterprise.context.ApplicationScoped;

/** Hands the lesson's steps to libs/saga-telemetry, which sends them to lab.saga-steps (ADR 0011). */
@ApplicationScoped
class LabSagaStepLog implements SagaStepLog {

    private final SagaTelemetry telemetry;

    LabSagaStepLog(SagaTelemetry telemetry) {
        this.telemetry = telemetry;
    }

    @Override
    public void record(Report report) {
        SagaStep step = SagaStep.of(report.lessonId(), SagaStep.Step.valueOf(report.step().name()), report.at())
                .withSagaType(SAGA_TYPE)
                .forPlayer(report.playerId(), report.amountCents());
        telemetry.record(report.rejected() ? step.rejected(report.reason()) : step.because(report.reason()));
    }
}
