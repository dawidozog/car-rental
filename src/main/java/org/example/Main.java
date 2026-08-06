package org.example;

import java.time.LocalDateTime;
import java.util.List;
import org.example.exception.CarUnavailableException;
import org.example.model.Car;
import org.example.model.enums.CarType;
import org.example.model.Reservation;
import org.example.service.CarRentalService;

/**
 * Tiny happy-path demo. The real proof of the requirements lives in the tests;
 * this just shows the API in use.
 */
public class Main {
    public static void main(String[] args) {
        CarRentalService rental = new CarRentalService(List.of(
                new Car("sedan-1", CarType.SEDAN),
                new Car("sedan-2", CarType.SEDAN),
                new Car("suv-1", CarType.SUV),
                new Car("van-1", CarType.VAN)));

        LocalDateTime start = LocalDateTime.now().plusDays(1).withNano(0);

        Reservation first = rental.reserve(CarType.SEDAN, start, 3);
        System.out.println("Booked: " + first);

        // Same type, overlapping window -> second sedan is used.
        Reservation second = rental.reserve(CarType.SEDAN, start.plusDays(1), 2);
        System.out.println("Booked: " + second);

        // Both sedans now busy for this window -> unavailable.
        try {
            rental.reserve(CarType.SEDAN, start.plusDays(1), 1);
        } catch (CarUnavailableException e) {
            System.out.println("Rejected as expected: " + e.getMessage());
        }

        // Cancelling frees the window again.
        rental.cancel(first);
        Reservation third = rental.reserve(CarType.SEDAN, start, 1);
        System.out.println("Booked after cancel: " + third);
    }
}
