package io.github.caidue.deuce.booking;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicInteger;

/** Gives every test its own future day, so tests sharing one database never compete for a slot. */
public final class TestSlots {

    public static final ZoneId CLUB = ZoneId.of("Europe/Berlin");
    private static final AtomicInteger NEXT_DAY = new AtomicInteger(30);

    private TestSlots() {}

    public static LocalDate freshDay() {
        return LocalDate.now(CLUB).plusDays(NEXT_DAY.getAndIncrement());
    }

    public static Instant at(LocalDate day, int hour) {
        return day.atTime(LocalTime.of(hour, 0)).atZone(CLUB).toInstant();
    }
}
