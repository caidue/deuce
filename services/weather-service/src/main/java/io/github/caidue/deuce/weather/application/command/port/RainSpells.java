package io.github.caidue.deuce.weather.application.command.port;

import io.github.caidue.deuce.weather.domain.RainSpell;

public interface RainSpells {

    void add(RainSpell spell);
}
