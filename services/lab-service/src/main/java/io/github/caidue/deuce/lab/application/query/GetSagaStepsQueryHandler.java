package io.github.caidue.deuce.lab.application.query;

import io.github.caidue.deuce.lab.application.query.port.LabReadModel;
import io.github.caidue.deuce.lab.application.query.view.StepView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class GetSagaStepsQueryHandler {

    private final LabReadModel readModel;

    GetSagaStepsQueryHandler(LabReadModel readModel) {
        this.readModel = readModel;
    }

    public List<StepView> handle(GetSagaStepsQuery query) {
        return readModel.steps(query.sagaId());
    }
}
