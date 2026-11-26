package io.github.caidue.deuce.lab.adapter.in.rest;

import io.github.caidue.deuce.lab.application.query.GetComparisonQuery;
import io.github.caidue.deuce.lab.application.query.GetComparisonQueryHandler;
import io.github.caidue.deuce.lab.application.query.view.ComparisonRow;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import java.util.List;

/** The saga variants side by side, from every finished lab run, for the UI's comparison view. */
@Path("/lab/comparison")
public class ComparisonResource {

    private final GetComparisonQueryHandler getComparison;

    ComparisonResource(GetComparisonQueryHandler getComparison) {
        this.getComparison = getComparison;
    }

    @GET
    public List<ComparisonRow> comparison() {
        return getComparison.handle(new GetComparisonQuery());
    }
}
