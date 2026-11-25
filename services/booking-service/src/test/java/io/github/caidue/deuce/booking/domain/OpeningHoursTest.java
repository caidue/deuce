package io.github.caidue.deuce.booking.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OpeningHoursTest {

    private static final OpeningHours SEVEN_TO_TEN =
            new OpeningHours(LocalTime.of(7, 0), LocalTime.of(22, 0), ZoneId.of("Europe/Berlin"));

    @ParameterizedTest
    @CsvSource({
        // Berlin is UTC+1 in November
        "2026-11-26T06:00:00Z, true",   // 07:00–08:00 local, first slot
        "2026-11-26T20:00:00Z, true",   // 21:00–22:00 local, last slot
        "2026-11-26T05:00:00Z, false",  // 06:00 local, before opening
        "2026-11-26T21:00:00Z, false",  // 22:00 local, ends after closing
        "2026-11-26T23:00:00Z, false"   // midnight local
    })
    void slotMustFitIntoTheDay(Instant startsAt, boolean open) {
        assertThat(SEVEN_TO_TEN.contains(new Slot(new CourtId("clay-1"), startsAt))).isEqualTo(open);
    }
}
