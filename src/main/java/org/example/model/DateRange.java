package org.example.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A half-open time interval {@code [start, end)}.
 *
 * <p>This is the single most important piece of logic in the system, so it is
 * isolated and tested on its own. The interval is <em>half-open</em> on
 * purpose: a rental that ends at exactly 10:00 and another that starts at
 * exactly 10:00 do <strong>not</strong> conflict. That lets a car be handed
 * straight from one customer to the next without a phantom clash, which is the
 * behaviour a real rental desk expects.
 *
 * <p>Two intervals overlap iff {@code start < other.end && other.start < end}.
 */
public final class DateRange {

    private final LocalDateTime start;
    private final LocalDateTime end;

    public DateRange(LocalDateTime start, LocalDateTime end) {
        this.start = Objects.requireNonNull(start, "start");
        this.end = Objects.requireNonNull(end, "end");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException(
                    "end (" + end + ") must be after start (" + start + ")");
        }
    }

    /**
     * Builds a range starting at {@code start} and lasting {@code days} whole days.
     */
    public static DateRange forDays(LocalDateTime start, int days) {
        Objects.requireNonNull(start, "start");
        if (days <= 0) {
            throw new IllegalArgumentException("days must be positive, was " + days);
        }
        return new DateRange(start, start.plusDays(days));
    }

    /** True when this interval and {@code other} share any instant. */
    public boolean overlaps(DateRange other) {
        Objects.requireNonNull(other, "other");
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public LocalDateTime start() {
        return start;
    }

    public LocalDateTime end() {
        return end;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof DateRange other
                && start.equals(other.start)
                && end.equals(other.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end);
    }

    @Override
    public String toString() {
        return "[" + start + " -> " + end + ")";
    }
}
