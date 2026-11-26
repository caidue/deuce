package io.github.caidue.deuce.booking.adapter.out.persistence;

import io.github.caidue.deuce.booking.application.command.port.CourtRepository;
import io.github.caidue.deuce.booking.domain.Court;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.OpeningHours;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
class JpaCourtRepository implements CourtRepository {

    private final EntityManager entityManager;

    JpaCourtRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Court> find(CourtId id) {
        return Optional.ofNullable(entityManager.find(CourtEntity.class, id.value()))
                .map(court -> new Court(id,
                        new OpeningHours(court.opensAt, court.closesAt, ZoneId.of(court.timeZone)), court.priceCents,
                        court.indoor));
    }

    @Override
    public List<CourtId> indoorCourts() {
        return entityManager.createQuery("select c.id from CourtEntity c where c.indoor = true order by c.id", String.class)
                .getResultStream().map(CourtId::new).toList();
    }
}
