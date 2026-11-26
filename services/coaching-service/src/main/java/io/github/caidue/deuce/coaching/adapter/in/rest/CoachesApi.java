package io.github.caidue.deuce.coaching.adapter.in.rest;

import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.Coach;
import io.github.caidue.deuce.coaching.adapter.in.rest.contract.model.CoachRegistration;
import io.github.caidue.deuce.coaching.adapter.in.rest.contract.resources.CoachesResource;
import io.github.caidue.deuce.coaching.application.command.RegisterCoachCommand;
import io.github.caidue.deuce.coaching.application.command.RegisterCoachUseCase;
import io.github.caidue.deuce.coaching.application.query.ListCoachesQuery;
import io.github.caidue.deuce.coaching.application.query.ListCoachesQueryHandler;
import jakarta.ws.rs.core.Response;
import java.util.List;

public class CoachesApi implements CoachesResource {

    private final ListCoachesQueryHandler listCoaches;
    private final RegisterCoachUseCase registerCoach;

    CoachesApi(ListCoachesQueryHandler listCoaches, RegisterCoachUseCase registerCoach) {
        this.listCoaches = listCoaches;
        this.registerCoach = registerCoach;
    }

    @Override
    public List<Coach> listCoaches() {
        return listCoaches.handle(new ListCoachesQuery()).stream()
                .map(view -> new Coach().id(view.id()).name(view.name()).lessonPriceCents(view.lessonPriceCents())
                        .courtFeeCents(view.courtFeeCents()))
                .toList();
    }

    @Override
    public Response registerCoach(String coachId, CoachRegistration registration) {
        if (registration == null || registration.getLessonPriceCents() == null || registration.getCourtFeeCents() == null) {
            throw new InvalidRequest("INVALID_COACH", "name, lessonPriceCents and courtFeeCents are required");
        }
        try {
            registerCoach.handle(new RegisterCoachCommand(coachId, registration.getName(),
                    registration.getLessonPriceCents(), registration.getCourtFeeCents()));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequest("INVALID_COACH", e.getMessage());
        }
        return Response.noContent().build();
    }
}
