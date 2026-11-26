package io.github.caidue.deuce.booking.application.command.port;

import io.github.caidue.deuce.booking.domain.Court;
import io.github.caidue.deuce.booking.domain.CourtId;
import java.util.List;
import java.util.Optional;

public interface CourtRepository {

    Optional<Court> find(CourtId id);

    /** The indoor courts, which rain does not stop. */
    List<CourtId> indoorCourts();
}
