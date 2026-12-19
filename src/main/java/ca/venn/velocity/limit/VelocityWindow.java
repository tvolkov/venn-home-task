package ca.venn.velocity.limit;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;

public record VelocityWindow(Instant dayStart, Instant dayEnd, Instant weekStart, Instant weekEnd) {

    public static VelocityWindow containing(Instant time) {
        LocalDate day = LocalDate.ofInstant(time, ZoneOffset.UTC);
        LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new VelocityWindow(
                startOf(day), startOf(day.plusDays(1)),
                startOf(monday), startOf(monday.plusWeeks(1)));
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(ZoneOffset.UTC).toInstant();
    }
}
