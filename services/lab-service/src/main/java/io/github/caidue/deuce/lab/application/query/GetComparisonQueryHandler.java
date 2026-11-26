package io.github.caidue.deuce.lab.application.query;

import io.github.caidue.deuce.lab.application.query.port.LabReadModel;
import io.github.caidue.deuce.lab.application.query.view.ComparisonRow;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/** All saga variants side by side, from every finished lab run (the README table is made the same way). */
@ApplicationScoped
public class GetComparisonQueryHandler {

    private final LabReadModel readModel;

    GetComparisonQueryHandler(LabReadModel readModel) {
        this.readModel = readModel;
    }

    public List<ComparisonRow> handle(GetComparisonQuery query) {
        return readModel.comparison();
    }
}
