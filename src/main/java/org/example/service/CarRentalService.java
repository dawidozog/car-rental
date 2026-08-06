package org.example.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.example.exception.CarUnavailableException;
import org.example.model.Car;
import org.example.model.enums.CarType;
import org.example.model.DateRange;
import org.example.model.Reservation;

/**
 * Books cars of a limited fleet against a calendar.
 *
 * <p><b>Core responsibility:</b> given a {@link CarType}, a start instant and a
 * number of days, hand out a specific {@link Car} that has no overlapping active
 * booking — or fail with {@link CarUnavailableException} when the fleet is fully
 * committed for that window. This "availability under finite inventory" is the
 * non-trivial part of the exercise and where the effort is concentrated.
 *
 * <h2>Design notes</h2>
 * <ul>
 *   <li><b>Instances, not counts.</b> Inventory is a list of {@link Car}s.
 *       Availability is "find a car of this type whose bookings don't clash",
 *       which is more faithful than decrementing a counter and lets a returned
 *       or cancelled window be reused immediately.</li>
 *   <li><b>Indexed for scale.</b> Cars are grouped by {@link CarType} and each
 *       car's bookings are held in their own list ({@code bookingsByCar}). An
 *       availability check therefore scans only <em>one car's</em> reservations,
 *       not the whole book. With a fleet in the thousands this is the difference
 *       between {@code O(carsOfType × totalReservations)} and
 *       {@code O(carsOfType × bookingsPerCar)}. The next lever, if ever needed,
 *       is to keep each car's bookings sorted by start and binary-search (or use
 *       an interval tree) for {@code O(log k)} overlap — left as a note.</li>
 *   <li><b>Injected {@link Clock}.</b> "Reservations can't start in the past" is
 *       a real rule, so the service needs to know "now" — but tests must be
 *       deterministic. The clock is injected; production uses the system clock.</li>
 *   <li><b>Pricing seam.</b> Cost is deliberately out of scope, but it slots in
 *       cleanly: a {@code PricingStrategy} (type + days -> money) injected here
 *       and invoked in {@link #reserve} would keep this class closed for
 *       modification. Left as a documented extension point.</li>
 *   <li><b>Concurrency (tradeoff).</b> This implementation is <em>not</em>
 *       thread-safe: {@code reserve} does a check-then-act over the booking
 *       index, so two concurrent callers could both grab the last car. A
 *       production version would synchronise per car-type (or use optimistic
 *       locking / a DB unique constraint on the booked interval). Single-threaded
 *       here to stay within scope; the boundary is called out so it can be
 *       hardened deliberately rather than by accident.</li>
 * </ul>
 */
public class CarRentalService {

    private final Map<CarType, List<Car>> carsByType = new EnumMap<>(CarType.class);
    private final Map<Car, List<Reservation>> bookingsByCar = new HashMap<>();
    private final List<Reservation> allReservations = new ArrayList<>();
    private final Clock clock;
    private long idSequence = 0; // plain counter: this service is single-threaded (see class doc)

    public CarRentalService(List<Car> fleet) {
        this(fleet, Clock.systemDefaultZone());
    }

    public CarRentalService(List<Car> fleet, Clock clock) {
        Objects.requireNonNull(fleet, "fleet");
        this.clock = Objects.requireNonNull(clock, "clock");
        for (Car car : fleet) {
            carsByType.computeIfAbsent(car.type(), t -> new ArrayList<>()).add(car);
            bookingsByCar.computeIfAbsent(car, c -> new ArrayList<>());
        }
    }

    /**
     * Reserves a car of {@code type} starting at {@code start} for {@code days} days.
     *
     * @return the created {@link Reservation}, bound to a specific car
     * @throws NullPointerException     if {@code type} or {@code start} is null
     * @throws IllegalArgumentException if {@code days <= 0} or {@code start} is in the past
     * @throws CarUnavailableException  if every car of that type is already booked
     *                                  for an overlapping window
     */
    public Reservation reserve(CarType type, LocalDateTime start, int days) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(start, "start");
        if (days <= 0) {
            throw new IllegalArgumentException("days must be positive, was " + days);
        }
        if (start.isBefore(LocalDateTime.now(clock))) {
            throw new IllegalArgumentException("start must not be in the past: " + start);
        }

        DateRange window = DateRange.forDays(start, days);

        Car car = firstFreeCar(type, window)
                .orElseThrow(() -> new CarUnavailableException(type, window));

        Reservation reservation = new Reservation("R" + (++idSequence), car, window);
        bookingsByCar.get(car).add(reservation);
        allReservations.add(reservation);
        return reservation;
    }

    /**
     * Cancels a booking, freeing its car for the window to be rebooked.
     * Idempotency is intentionally not offered: cancelling twice is a caller bug.
     */
    public void cancel(Reservation reservation) {
        Objects.requireNonNull(reservation, "reservation");
        if (!allReservations.contains(reservation)) {
            throw new IllegalArgumentException("Unknown reservation: " + reservation.id());
        }
        reservation.cancel();
    }

    /** Alias for {@link #cancel}: returning a car frees its window, same effect here. */
    public void returnCar(Reservation reservation) {
        cancel(reservation);
    }

    /** How many cars of {@code type} are free for the given window right now. */
    public long availableCount(CarType type, DateRange window) {
        return carsOf(type).stream()
                .filter(car -> isFree(car, window))
                .count();
    }

    /** Immutable snapshot of all reservations ever made (active and cancelled). */
    public List<Reservation> reservations() {
        return List.copyOf(allReservations);
    }

    private Optional<Car> firstFreeCar(CarType type, DateRange window) {
        return carsOf(type).stream()
                .filter(car -> isFree(car, window))
                .findFirst();
    }

    /**
     * Free iff none of <em>this car's own</em> active bookings clash. Because the
     * index already groups bookings by car, no car-identity check is needed here
     * and the whole reservation book is never scanned.
     */
    private boolean isFree(Car car, DateRange window) {
        return bookingsByCar.get(car).stream()
                .noneMatch(r -> r.isActive() && r.period().overlaps(window));
    }

    private List<Car> carsOf(CarType type) {
        return carsByType.getOrDefault(type, List.of());
    }
}
