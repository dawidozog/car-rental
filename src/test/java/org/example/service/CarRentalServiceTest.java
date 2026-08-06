package org.example.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.example.exception.CarUnavailableException;
import org.example.model.Car;
import org.example.model.enums.CarType;
import org.example.model.DateRange;
import org.example.model.Reservation;
import org.junit.jupiter.api.Test;

/**
 * Behavioural proof that the service meets each requirement in the brief:
 * reserve a car of a given type, for a date/time and a number of days, from a
 * limited fleet.
 *
 * <p>A fixed {@link Clock} pins "now" so the "no bookings in the past" rule is
 * deterministic and the tests never depend on wall-clock time.
 */
class CarRentalServiceTest {

    private static final ZoneId ZONE = ZoneOffset.UTC;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 1, 9, 0);
    private final Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    private final LocalDateTime tomorrow = NOW.plusDays(1);

    private CarRentalService serviceWith(Car... cars) {
        return new CarRentalService(List.of(cars), clock);
    }

    // --- Requirement: reserve a car of a given type for a date/time and N days ---

    @Test
    void reservesEachCarType() {
        CarRentalService service = serviceWith(
                new Car("s1", CarType.SEDAN),
                new Car("u1", CarType.SUV),
                new Car("v1", CarType.VAN));

        for (CarType type : CarType.values()) {
            Reservation r = service.reserve(type, tomorrow, 2);
            assertEquals(type, r.car().type());
            assertEquals(tomorrow, r.start());
            assertEquals(tomorrow.plusDays(2), r.end());
            assertTrue(r.isActive());
        }
    }

    // --- Requirement: the number of cars of each type is limited ---

    @Test
    void exhaustsInventoryWhenAllCarsOfTypeAreBookedForTheWindow() {
        CarRentalService service = serviceWith(
                new Car("s1", CarType.SEDAN),
                new Car("s2", CarType.SEDAN));

        Reservation first = service.reserve(CarType.SEDAN, tomorrow, 3);
        Reservation second = service.reserve(CarType.SEDAN, tomorrow.plusDays(1), 1);

        // Two distinct cars were handed out...
        assertNotEquals(first.car(), second.car());

        // ...and a third overlapping request has nothing left.
        assertThrows(CarUnavailableException.class,
                () -> service.reserve(CarType.SEDAN, tomorrow.plusDays(1), 1));
    }

    @Test
    void carTypesHaveIndependentInventory() {
        CarRentalService service = serviceWith(
                new Car("s1", CarType.SEDAN),
                new Car("u1", CarType.SUV));

        service.reserve(CarType.SEDAN, tomorrow, 5); // sedan fully booked
        // SUV is untouched and still bookable for the same window.
        Reservation suv = service.reserve(CarType.SUV, tomorrow, 5);
        assertEquals(CarType.SUV, suv.car().type());
    }

    // --- Overlap semantics on a single car ---

    @Test
    void sameCarReusedForNonOverlappingWindows() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));

        Reservation first = service.reserve(CarType.SEDAN, tomorrow, 2);
        Reservation second = service.reserve(CarType.SEDAN, tomorrow.plusDays(5), 2);

        assertEquals(first.car(), second.car(), "only one car exists; it is reused");
    }

    @Test
    void backToBackReservationsBothSucceed() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));

        Reservation first = service.reserve(CarType.SEDAN, tomorrow, 2);
        // Starts exactly when the first ends -> allowed on the same car.
        Reservation second = service.reserve(CarType.SEDAN, first.end(), 2);

        assertEquals(first.car(), second.car());
    }

    @Test
    void overlappingRequestOnSingleCarFails() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));

        service.reserve(CarType.SEDAN, tomorrow, 3);
        assertThrows(CarUnavailableException.class,
                () -> service.reserve(CarType.SEDAN, tomorrow.plusDays(1), 3));
    }

    // --- Lifecycle: cancel / return frees the window ---

    @Test
    void cancellingFreesTheCarForRebooking() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));

        Reservation first = service.reserve(CarType.SEDAN, tomorrow, 3);
        // Fleet full for the window...
        assertThrows(CarUnavailableException.class,
                () -> service.reserve(CarType.SEDAN, tomorrow, 3));

        service.cancel(first);

        // ...and free again once cancelled.
        Reservation rebooked = service.reserve(CarType.SEDAN, tomorrow, 3);
        assertTrue(rebooked.isActive());
    }

    @Test
    void cannotCancelTheSameReservationTwice() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));
        Reservation r = service.reserve(CarType.SEDAN, tomorrow, 1);

        service.cancel(r);
        assertThrows(IllegalStateException.class, () -> service.cancel(r));
    }

    @Test
    void returningACarBehavesLikeCancel() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));
        Reservation r = service.reserve(CarType.SEDAN, tomorrow, 2);

        service.returnCar(r);
        Reservation rebooked = service.reserve(CarType.SEDAN, tomorrow, 2);
        assertTrue(rebooked.isActive());
    }

    // --- Input validation ---

    @Test
    void rejectsNonPositiveDays() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));
        assertThrows(IllegalArgumentException.class,
                () -> service.reserve(CarType.SEDAN, tomorrow, 0));
        assertThrows(IllegalArgumentException.class,
                () -> service.reserve(CarType.SEDAN, tomorrow, -3));
    }

    @Test
    void rejectsStartInThePast() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));
        assertThrows(IllegalArgumentException.class,
                () -> service.reserve(CarType.SEDAN, NOW.minusMinutes(1), 1));
    }

    @Test
    void rejectsNullArguments() {
        CarRentalService service = serviceWith(new Car("s1", CarType.SEDAN));
        assertThrows(NullPointerException.class,
                () -> service.reserve(null, tomorrow, 1));
        assertThrows(NullPointerException.class,
                () -> service.reserve(CarType.SEDAN, null, 1));
    }

    @Test
    void availableCountReflectsBookings() {
        CarRentalService service = serviceWith(
                new Car("s1", CarType.SEDAN),
                new Car("s2", CarType.SEDAN));
        DateRange window = DateRange.forDays(tomorrow, 2);

        assertEquals(2, service.availableCount(CarType.SEDAN, window));
        service.reserve(CarType.SEDAN, tomorrow, 2);
        assertEquals(1, service.availableCount(CarType.SEDAN, window));
    }
}
