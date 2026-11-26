package io.github.caidue.deuce.weather.adapter.out.persistence;

import io.github.caidue.deuce.weather.application.command.port.RainSpells;
import io.github.caidue.deuce.weather.domain.RainSpell;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;

@ApplicationScoped
class JpaRainSpells implements RainSpells {

    private final EntityManager entityManager;

    JpaRainSpells(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void add(RainSpell spell) {
        RainSpellEntity entity = new RainSpellEntity();
        entity.id = spell.id();
        entity.startsAt = spell.startsAt();
        entity.endsAt = spell.endsAt();
        entityManager.persist(entity);
    }
}
