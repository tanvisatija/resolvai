package com.resolveai.sla;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BusinessHoursCalculatorTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    /** Mon-Fri, 09:00-17:00 UTC, no holidays. */
    private static BusinessHoursCalculator standard() {
        return new BusinessHoursCalculator(UTC, LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), Set.of());
    }

    private static Instant utc(String isoDateTime) {
        return Instant.parse(isoDateTime);
    }

    @Test
    void addsMinutesInsideASingleWorkingDay() {
        // Wednesday 10:00 + 120 working minutes = same day 12:00.
        assertEquals(utc("2026-03-04T12:00:00Z"),
                standard().addWorkingMinutes(utc("2026-03-04T10:00:00Z"), 120));
    }

    @Test
    void rollsOverToTheNextWorkingDayWhenTheDayRunsOut() {
        // Wednesday 16:00 has 60 minutes left; the remaining 60 land at Thursday 10:00.
        assertEquals(utc("2026-03-05T10:00:00Z"),
                standard().addWorkingMinutes(utc("2026-03-04T16:00:00Z"), 120));
    }

    @Test
    void skipsTheWeekend() {
        // Friday 16:00 + 2 working hours: one hour Friday, one hour from Monday 09:00.
        assertEquals(utc("2026-03-09T10:00:00Z"),
                standard().addWorkingMinutes(utc("2026-03-06T16:00:00Z"), 120));
    }

    @Test
    void snapsAStartOutsideTheWindowForwardToTheNextOpening() {
        // Raised Saturday night; the clock only starts Monday 09:00, so 60 minutes lands at 10:00.
        assertEquals(utc("2026-03-09T10:00:00Z"),
                standard().addWorkingMinutes(utc("2026-03-07T22:30:00Z"), 60));
        // Raised before opening on a working day.
        assertEquals(utc("2026-03-04T09:30:00Z"),
                standard().addWorkingMinutes(utc("2026-03-04T03:00:00Z"), 30));
    }

    @Test
    void skipsHolidays() {
        BusinessHoursCalculator withHoliday = new BusinessHoursCalculator(
                UTC, LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                Set.of(LocalDate.of(2026, 3, 5)));
        // Wednesday 16:00 + 120: 60 on Wednesday, then Thursday is a holiday, so Friday 10:00.
        assertEquals(utc("2026-03-06T10:00:00Z"),
                withHoliday.addWorkingMinutes(utc("2026-03-04T16:00:00Z"), 120));
    }

    @Test
    void countsOnlyWorkingMinutesBetweenTwoInstants() {
        // Friday 16:00 to Monday 10:00 is 2 working hours, not 66 wall-clock hours.
        assertEquals(120, standard().workingMinutesBetween(
                utc("2026-03-06T16:00:00Z"), utc("2026-03-09T10:00:00Z")));
    }

    @Test
    void countsZeroAcrossAClosedStretch() {
        // Saturday morning to Sunday evening contains no working time at all.
        assertEquals(0, standard().workingMinutesBetween(
                utc("2026-03-07T09:00:00Z"), utc("2026-03-08T20:00:00Z")));
    }

    @Test
    void addAndCountAreInverses() {
        BusinessHoursCalculator calculator = standard();
        Instant start = utc("2026-03-04T14:20:00Z");
        for (long minutes : new long[]{15, 90, 480, 1_200, 5_000}) {
            Instant deadline = calculator.addWorkingMinutes(start, minutes);
            assertEquals(minutes, calculator.workingMinutesBetween(start, deadline),
                    "round trip failed for " + minutes + " minutes");
        }
    }

    @Test
    void reportsWhetherAnInstantIsWithinBusinessHours() {
        BusinessHoursCalculator calculator = standard();
        assertTrue(calculator.isWithinBusinessHours(utc("2026-03-04T09:00:00Z")));
        assertTrue(calculator.isWithinBusinessHours(utc("2026-03-04T16:59:00Z")));
        assertFalse(calculator.isWithinBusinessHours(utc("2026-03-04T17:00:00Z")), "close is exclusive");
        assertFalse(calculator.isWithinBusinessHours(utc("2026-03-07T12:00:00Z")), "Saturday");
    }

    @Test
    void honoursTheCalendarZoneRatherThanUtc() {
        BusinessHoursCalculator newYork = new BusinessHoursCalculator(
                ZoneId.of("America/New_York"), LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), Set.of());
        // 14:00 UTC on a Wednesday in March is 10:00 in New York — inside the window.
        assertTrue(newYork.isWithinBusinessHours(utc("2026-03-04T14:00:00Z")));
        // 08:00 UTC is 03:00 in New York — outside it.
        assertFalse(newYork.isWithinBusinessHours(utc("2026-03-04T08:00:00Z")));
    }

    @Test
    void treatsDaylightSavingAsALocalWindowShift() {
        BusinessHoursCalculator newYork = new BusinessHoursCalculator(
                ZoneId.of("America/New_York"), LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), Set.of());
        // US DST begins Sunday 2026-03-08. Friday 16:00 EST + 120 working minutes lands at
        // Monday 10:00 EDT, which is 14:00 UTC rather than the 15:00 UTC it would have been.
        assertEquals(utc("2026-03-09T14:00:00Z"),
                newYork.addWorkingMinutes(utc("2026-03-06T21:00:00Z"), 120));
    }

    @Test
    void returnsTheStartForANonPositiveAllowance() {
        Instant start = utc("2026-03-04T10:00:00Z");
        assertEquals(start, standard().addWorkingMinutes(start, 0));
        assertEquals(start, standard().addWorkingMinutes(start, -30));
    }

    @Test
    void rejectsAnUnusableCalendar() {
        assertThrows(IllegalArgumentException.class, () -> new BusinessHoursCalculator(
                UTC, LocalTime.of(17, 0), LocalTime.of(9, 0),
                EnumSet.of(DayOfWeek.MONDAY), Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new BusinessHoursCalculator(
                UTC, LocalTime.of(9, 0), LocalTime.of(17, 0),
                EnumSet.noneOf(DayOfWeek.class), Set.of()));
    }
}
