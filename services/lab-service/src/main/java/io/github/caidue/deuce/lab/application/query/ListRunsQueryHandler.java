package io.github.caidue.deuce.lab.application.query;

import io.github.caidue.deuce.lab.application.query.port.LabReadModel;
import io.github.caidue.deuce.lab.application.query.view.RunView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListRunsQueryHandler {

    private final LabReadModel readModel;

    ListRunsQueryHandler(LabReadModel readModel) {
        this.readModel = readModel;
    }

    public List<RunView> handle(ListRunsQuery query) {
        return readModel.runs(Math.clamp(query.limit(), 1, 200));
    }
}
