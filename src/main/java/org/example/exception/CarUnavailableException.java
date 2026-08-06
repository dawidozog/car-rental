package org.example.exception;

import org.example.model.enums.CarType;
import org.example.model.DateRange;

/**
 * Thrown when no car of the requested type is free for the whole requested
 * window — i.e. every car of that type already has an overlapping booking.
 *
 * <p>This is a domain outcome (the fleet is finite), not a programming error,
 * but it is modelled as an unchecked exception per the agreed design: a caller
 * asks to reserve and either gets a {@code Reservation} back or is told, loudly,
 * that the fleet is fully booked.
 */
public class CarUnavailableException extends RuntimeException {

    private final CarType type;
    private final DateRange requested;

    public CarUnavailableException(CarType type, DateRange requested) {
        super("No " + type + " available for " + requested);
        this.type = type;
        this.requested = requested;
    }

    public CarType type() {
        return type;
    }

    public DateRange requested() {
        return requested;
    }
}
