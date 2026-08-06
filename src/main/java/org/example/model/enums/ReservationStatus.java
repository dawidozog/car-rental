package org.example.model.enums;

/**
 * Lifecycle of a reservation.
 *
 * <p>Only {@link #ACTIVE} reservations hold a car; {@link #CANCELLED} ones are
 * kept for history but no longer block availability.
 */
public enum ReservationStatus {
    ACTIVE,
    CANCELLED
}
