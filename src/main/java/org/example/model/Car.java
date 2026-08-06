package org.example.model;

import org.example.model.enums.CarType;

import java.util.Objects;

/**
 * A single physical vehicle in the fleet.
 *
 * <p>We model inventory as individual instances rather than a per-type counter.
 * A reservation therefore binds to a specific {@code Car}, which makes
 * availability a natural question ("does this car have a clashing booking?")
 * and keeps the door open for per-car attributes later (mileage, plate,
 * location) without reworking the core.
 *
 * <p>Identity is the {@code id}: two handles to the same car are equal, two
 * different cars of the same type are not.
 */
public final class Car {

    private final String id;
    private final CarType type;

    public Car(String id, CarType type) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
    }

    public String id() {
        return id;
    }

    public CarType type() {
        return type;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Car other && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return type + "#" + id;
    }
}
