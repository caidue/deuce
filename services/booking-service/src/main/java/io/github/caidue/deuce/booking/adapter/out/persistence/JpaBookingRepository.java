package io.github.caidue.deuce.booking.adapter.out.persistence;

import io.github.caidue.deuce.booking.application.command.port.BookingRepository;
import io.github.caidue.deuce.booking.domain.Booking;
import io.github.caidue.deuce.booking.domain.BookingId;
import io.github.caidue.deuce.booking.domain.BookingRejectedException;
import io.github.caidue.deuce.booking.domain.BookingRejectedException.Reason;
import io.github.caidue.deuce.booking.domain.BookingStatus;
import io.github.caidue.deuce.booking.domain.CourtId;
import io.github.caidue.deuce.booking.domain.PlayerId;
import io.github.caidue.deuce.booking.domain.Slot;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;

@ApplicationScoped
class JpaBookingRepository implements BookingRepository {

    /** Partial unique index from V1__courts_and_bookings.sql: one confirmed booking per slot. */
    static final String ONE_CONFIRMED_BOOKING_PER_SLOT = "booking_confirmed_slot_unique";

    private final EntityManager entityManager;

    JpaBookingRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public Optional<Booking> find(BookingId id) {
        return Optional.ofNullable(entityManager.find(BookingEntity.class, id.value())).map(JpaBookingRepository::toDomain);
    }

    @Override
    public boolean isBooked(Slot slot) {
        return entityManager.createQuery("""
                        select count(b) from BookingEntity b
                        where b.courtId = :court and b.startsAt = :startsAt and b.status = 'CONFIRMED'
                        """, Long.class)
                .setParameter("court", slot.court().value())
                .setParameter("startsAt", slot.startsAt())
                .getSingleResult() > 0;
    }

    @Override
    public void add(Booking booking) {
        BookingEntity entity = new BookingEntity();
        entity.id = booking.id().value();
        entity.courtId = booking.slot().court().value();
        entity.kind = booking.kind().name();
        entity.playerId = booking.player().value();
        entity.players.addAll(booking.players().stream().map(PlayerId::value).toList());
        entity.priceCents = booking.kind() == Booking.Kind.DOUBLES ? booking.priceCents() : null;
        entity.sagaType = booking.sagaType();
        entity.startsAt = booking.slot().startsAt();
        entity.status = booking.status().name();
        entity.holdExpiresAt = booking.holdExpiresAt();
        entityManager.persist(entity);
        flush();
    }

    @Override
    public void update(Booking booking) {
        BookingEntity entity = entityManager.find(BookingEntity.class, booking.id().value());
        if (entity == null || entity.version != booking.version()) {
            throw new OptimisticLockException("Booking " + booking.id() + " was changed concurrently");
        }
        entity.status = booking.status().name();
        entity.failureReason = booking.failureReason();
        entity.courtId = booking.slot().court().value();   // a rained-out booking can move indoors
        entity.rainedOutAt = booking.rainedOutAt();
        flush();
    }

    @Override
    public List<Booking> confirmedOutdoorStartingIn(Instant from, Instant until) {
        return entityManager.createQuery("""
                        select b from BookingEntity b, CourtEntity c
                        where c.id = b.courtId and c.indoor = false and b.status = 'CONFIRMED'
                          and b.startsAt >= :from and b.startsAt < :until
                        order by b.startsAt, b.holdExpiresAt
                        """, BookingEntity.class)
                .setParameter("from", from)
                .setParameter("until", until)
                .getResultStream().map(JpaBookingRepository::toDomain).toList();
    }

    @Override
    public List<Booking> rainedOutAtOrBefore(Instant cutoff) {
        return entityManager.createQuery("""
                        select b from BookingEntity b where b.status = 'RAINED_OUT' and b.rainedOutAt <= :cutoff
                        """, BookingEntity.class)
                .setParameter("cutoff", cutoff)
                .getResultStream().map(JpaBookingRepository::toDomain).toList();
    }

    private void flush() {
        try {
            entityManager.flush();
        } catch (ConstraintViolationException e) {
            throw translate(e);
        } catch (PersistenceException e) {
            if (e.getCause() instanceof ConstraintViolationException violation) {
                throw translate(violation);
            }
            throw e;
        }
    }

    private static RuntimeException translate(ConstraintViolationException e) {
        if (ONE_CONFIRMED_BOOKING_PER_SLOT.equals(e.getConstraintName())) {
            return new BookingRejectedException(Reason.SLOT_BOOKED, "The slot is already booked");
        }
        return e;
    }

    private static Booking toDomain(BookingEntity entity) {
        return Booking.restore(
                new BookingId(entity.id),
                new Slot(new CourtId(entity.courtId), entity.startsAt),
                Booking.Kind.valueOf(entity.kind),
                entity.players.stream().map(PlayerId::new).toList(),
                entity.priceCents == null ? 0 : entity.priceCents,
                entity.sagaType,
                BookingStatus.valueOf(entity.status),
                entity.failureReason,
                entity.holdExpiresAt,
                entity.rainedOutAt,
                entity.version);
    }
}
