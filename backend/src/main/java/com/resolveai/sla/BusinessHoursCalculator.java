package com.resolveai.sla;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Set;

/**
 * Maps wall-clock instants onto a working-hours calendar.
 *
 * <p>All arithmetic is done in the calendar's own zone so that daylight-saving shifts move the
 * business window with local time rather than sliding it by an hour. The two operations are
 * inverses of each other: {@code workingMinutesBetween(t, addWorkingMinutes(t, n)) == n}.
 */
public final class BusinessHoursCalculator {

    /** Bounds the day-walk so a misconfigured calendar cannot spin forever. */
    private static final int MAX_DAYS_SCANNED = 3660;

    private final ZoneId zone;
    private final LocalTime windowStart;
    private final LocalTime windowEnd;
    private final Set<DayOfWeek> workDays;
    private final Set<LocalDate> holidays;

    public BusinessHoursCalculator(ZoneId zone,
                                   LocalTime windowStart,
                                   LocalTime windowEnd,
                                   Set<DayOfWeek> workDays,
                                   Set<LocalDate> holidays) {
        if (!windowEnd.isAfter(windowStart)) {
            throw new IllegalArgumentException("Business window end must be after its start");
        }
        if (workDays.isEmpty()) {
            throw new IllegalArgumentException("Business calendar needs at least one working day");
        }
        this.zone = zone;
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
        this.workDays = Set.copyOf(workDays);
        this.holidays = Set.copyOf(holidays);
    }

    /**
     * Returns the instant reached after {@code minutes} of working time elapse from {@code from}.
     * A start outside the business window is first snapped forward to the next window opening, so
     * a ticket raised at 2am Sunday gets its full allowance starting Monday morning.
     */
    public Instant addWorkingMinutes(Instant from, long minutes) {
        if (minutes <= 0) {
            return from;
        }
        ZonedDateTime cursor = from.atZone(zone);
        long remaining = minutes;

        for (int scanned = 0; scanned < MAX_DAYS_SCANNED; scanned++) {
            LocalDate date = cursor.toLocalDate();
            if (!isWorkingDay(date)) {
                cursor = openingOf(date.plusDays(1));
                continue;
            }
            ZonedDateTime open = openingOf(date);
            ZonedDateTime close = closingOf(date);
            if (cursor.isBefore(open)) {
                cursor = open;
            }
            if (!cursor.isBefore(close)) {
                cursor = openingOf(date.plusDays(1));
                continue;
            }
            long availableMinutes = Duration.between(cursor, close).toMinutes();
            if (availableMinutes >= remaining) {
                return cursor.plusMinutes(remaining).toInstant();
            }
            remaining -= availableMinutes;
            cursor = openingOf(date.plusDays(1));
        }
        // Unreachable for any sane calendar; fail open rather than loop.
        return cursor.toInstant();
    }

    /** Counts only the working minutes falling between the two instants. */
    public long workingMinutesBetween(Instant from, Instant to) {
        if (!to.isAfter(from)) {
            return 0;
        }
        ZonedDateTime start = from.atZone(zone);
        ZonedDateTime end = to.atZone(zone);
        long total = 0;

        LocalDate date = start.toLocalDate();
        LocalDate lastDate = end.toLocalDate();
        for (int scanned = 0; scanned <= MAX_DAYS_SCANNED && !date.isAfter(lastDate); scanned++) {
            if (isWorkingDay(date)) {
                ZonedDateTime open = openingOf(date);
                ZonedDateTime close = closingOf(date);
                ZonedDateTime overlapStart = start.isAfter(open) ? start : open;
                ZonedDateTime overlapEnd = end.isBefore(close) ? end : close;
                if (overlapEnd.isAfter(overlapStart)) {
                    total += Duration.between(overlapStart, overlapEnd).toMinutes();
                }
            }
            date = date.plusDays(1);
        }
        return total;
    }

    /** True when {@code at} falls inside the business window. */
    public boolean isWithinBusinessHours(Instant at) {
        ZonedDateTime moment = at.atZone(zone);
        LocalDate date = moment.toLocalDate();
        return isWorkingDay(date)
                && !moment.isBefore(openingOf(date))
                && moment.isBefore(closingOf(date));
    }

    private boolean isWorkingDay(LocalDate date) {
        return workDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
    }

    /**
     * Resolves a local wall-clock time on the given date. {@code atZone} pushes forward through
     * a DST gap and picks the earlier offset in an overlap, which is what a support desk expects.
     */
    private ZonedDateTime openingOf(LocalDate date) {
        return date.atTime(windowStart).atZone(zone);
    }

    private ZonedDateTime closingOf(LocalDate date) {
        return date.atTime(windowEnd).atZone(zone);
    }
}
