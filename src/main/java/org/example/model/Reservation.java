package org.example.model;

import org.example.model.enums.ReservationStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * A booking of one specific {@link Car} for one {@link DateRange}.
 *
 * <p>The {@code status} is the only mutable part and transitions
 * {@code ACTIVE -> CANCELLED} at most once. Cancellation lives here (rather than
 * as a free-floating flag in the service) so the reservation guards its own
 * invariant. Creation and ownership are still driven by the service, which
 * assigns ids and tracks the booking; constructing one directly just yields an
 * unregistered value object.
 */
public final class Reservation {

    private final String id;
    private final Car car;
    private final DateRange period;
    private ReservationStatus status;

    public Reservation(String id, Car car, DateRange period) {
        this.id = Objects.requireNonNull(id, "id");
        this.car = Objects.requireNonNull(car, "car");
        this.period = Objects.requireNonNull(period, "period");
        this.status = ReservationStatus.ACTIVE;
    }

    /** Marks this booking cancelled, freeing the car's window for reuse. */
    public void cancel() {
        if (status == ReservationStatus.CANCELLED) {
            throw new IllegalStateException("Reservation " + id + " is already cancelled");
        }
        status = ReservationStatus.CANCELLED;
    }

    public boolean isActive() {
        return status == ReservationStatus.ACTIVE;
    }

    public String id() {
        return id;
    }

    public Car car() {
        return car;
    }

    public DateRange period() {
        return period;
    }

    public LocalDateTime start() {
        return period.start();
    }

    public LocalDateTime end() {
        return period.end();
    }

    public ReservationStatus status() {
        return status;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Reservation other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Reservation{" + id + ", " + car + ", " + period + ", " + status + "}";
    }
}
