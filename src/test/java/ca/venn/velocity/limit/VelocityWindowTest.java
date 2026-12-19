package ca.venn.velocity.limit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VelocityWindowTest {

    @ParameterizedTest(name = "{0}: day {1}, week {2}")
    @CsvSource({
            "2000-01-01T00:00:00Z, 2000-01-01, 1999-12-27",
            "2000-01-02T23:59:59Z, 2000-01-02, 1999-12-27",
            "2000-01-03T00:00:00Z, 2000-01-03, 2000-01-03",
            "2000-02-29T12:00:00Z, 2000-02-29, 2000-02-28"
    })
    void usesUtcDaysAndWeeksStartingOnMonday(Instant time, String day, String monday) {
        Instant dayStart = Instant.parse(day + "T00:00:00Z");
        Instant weekStart = Instant.parse(monday + "T00:00:00Z");

        assertThat(VelocityWindow.containing(time)).isEqualTo(new VelocityWindow(
                dayStart, dayStart.plusSeconds(86_400),
                weekStart, weekStart.plusSeconds(7 * 86_400)));
    }
}
