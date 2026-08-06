package org.example.model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * The overlap rule is the crux of the system, so it is tested in isolation,
 * including the boundary that half-open intervals exist to get right.
 */
class DateRangeTest {

    private static final LocalDateTime T10 = LocalDateTime.of(2026, 1, 1, 10, 0);
    private static final LocalDateTime T12 = LocalDateTime.of(2026, 1, 1, 12, 0);
    private static final LocalDateTime T14 = LocalDateTime.of(2026, 1, 1, 14, 0);
    private static final LocalDateTime T16 = LocalDateTime.of(2026, 1, 1, 16, 0);

    @Test
    void overlappingRangesAreDetected() {
        DateRange a = new DateRange(T10, T14);
        DateRange b = new DateRange(T12, T16);
        assertTrue(a.overlaps(b));
        assertTrue(b.overlaps(a), "overlap is symmetric");
    }

    @Test
    void containedRangeOverlaps() {
        DateRange outer = new DateRange(T10, T16);
        DateRange inner = new DateRange(T12, T14);
        assertTrue(outer.overlaps(inner));
        assertTrue(inner.overlaps(outer));
    }

    @Test
    void touchingRangesDoNotOverlap() {
        // One ends exactly when the next begins: a car handed straight over.
        DateRange earlier = new DateRange(T10, T12);
        DateRange later = new DateRange(T12, T14);
        assertFalse(earlier.overlaps(later));
        assertFalse(later.overlaps(earlier));
    }

    @Test
    void disjointRangesDoNotOverlap() {
        assertFalse(new DateRange(T10, T12).overlaps(new DateRange(T14, T16)));
    }

    @Test
    void endMustBeAfterStart() {
        assertThrows(IllegalArgumentException.class, () -> new DateRange(T14, T10));
        assertThrows(IllegalArgumentException.class, () -> new DateRange(T10, T10));
    }

    @Test
    void forDaysRejectsNonPositiveDays() {
        assertThrows(IllegalArgumentException.class, () -> DateRange.forDays(T10, 0));
        assertThrows(IllegalArgumentException.class, () -> DateRange.forDays(T10, -1));
    }
}
