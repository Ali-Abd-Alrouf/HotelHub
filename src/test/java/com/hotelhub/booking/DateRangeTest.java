package com.hotelhub.booking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DateRangeTest {
    private final LocalDate start = LocalDate.of(2024, 3, 10);
    private final LocalDate end = LocalDate.of(2024, 3, 13);
    private final DateRange original = new DateRange(start, end);

    @Test
    void countsThreeNightsExcludingCheckout() {
        assertEquals(start, original.getCheckIn());
        assertEquals(end, original.getCheckOut());
        assertEquals(3, original.getNights());
    }

    @ParameterizedTest
    @CsvSource({
            "2024-03-10, 2024-03-11, 1",
            "2023-04-29, 2023-05-02, 3",
            "2023-12-31, 2024-01-02, 2",
            "2024-02-28, 2024-03-01, 2",
            "2023-02-28, 2023-03-01, 1"
    })
    void countsNightsAcrossCalendarBoundaries(LocalDate from, LocalDate to, long nights) {
        assertEquals(nights, new DateRange(from, to).getNights());
    }

    @Test
    void requiresBothDates() {
        assertThrows(InvalidDateRangeException.class, () -> new DateRange(null, end));
        assertThrows(InvalidDateRangeException.class, () -> new DateRange(start, null));
        assertThrows(InvalidDateRangeException.class, () -> new DateRange(null, null));
    }

    @Test
    void rejectsEqualOrReversedDates() {
        assertThrows(InvalidDateRangeException.class, () -> new DateRange(start, start));
        assertThrows(InvalidDateRangeException.class, () -> new DateRange(end, start));
    }

    @Test
    void comparesByBothDates() {
        DateRange copy = new DateRange(start, end);
        assertEquals(original, copy);
        assertEquals(original.hashCode(), copy.hashCode());
        assertNotEquals(original, new DateRange(start.plusDays(1), end));
        assertNotEquals(original, new DateRange(start, end.plusDays(1)));
    }

    @ParameterizedTest
    @CsvSource({
            "8, 10, false",
            "9, 11, true",
            "11, 12, true",
            "12, 14, true",
            "13, 15, false",
            "10, 13, true",
            "8, 15, true"
    })
    void checksOverlapInBothDirections(int from, int to, boolean expected) {
        DateRange other = new DateRange(start.withDayOfMonth(from), start.withDayOfMonth(to));
        assertEquals(expected, original.overlaps(other));
        assertEquals(expected, other.overlaps(original));
    }
}
