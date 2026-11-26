package io.github.caidue.deuce.coaching.application.query;

import io.github.caidue.deuce.coaching.application.query.port.CoachingReadModel;
import io.github.caidue.deuce.coaching.application.query.view.CoachView;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class ListCoachesQueryHandler {

    private final CoachingReadModel readModel;

    ListCoachesQueryHandler(CoachingReadModel readModel) {
        this.readModel = readModel;
    }

    public List<CoachView> handle(ListCoachesQuery query) {
        return readModel.coaches();
    }
}
