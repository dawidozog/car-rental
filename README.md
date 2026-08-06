# Car Rental — Technical Assessment

A simulated car rental system in Java. It reserves a car of a given **type**,
from a **date/time**, for a **number of days**, out of a **finite fleet**, and
proves the behaviour with unit tests.

## Running

```
mvn test        # run the unit tests (the proof of requirements)
mvn compile exec:java -Dexec.mainClass=org.example.Main   # optional demo
```

Java 21 (LTS), JUnit 5.

## Design at a glance

Packaged by responsibility so the domain, the orchestration and the failure
modes stay separate:

```
org.example
├── Main                      demo entry point
├── model/                    the domain (pure, no service dependencies)
│   ├── Car
│   ├── DateRange
│   ├── Reservation
│   └── enums/
│       ├── CarType
│       └── ReservationStatus
├── service/
│   └── CarRentalService      books/cancels against the fleet
└── exception/
    └── CarUnavailableException
```

| Type | Responsibility |
|------|----------------|
| `model.CarType` | The fixed set of three car types (Sedan, SUV, Van). |
| `model.Car` | One physical vehicle (id + type). Inventory is instances, not a counter. |
| `model.DateRange` | A half-open interval `[start, end)` and the `overlaps` rule. |
| `model.Reservation` | A booking of one car for one range, with an ACTIVE→CANCELLED lifecycle. |
| `service.CarRentalService` | Books/cancels against the fleet; enforces availability. |
| `exception.CarUnavailableException` | Signals the fleet is fully committed for a window. |

Enums live in `model.enums`, kept apart from the richer domain objects
(`Car`, `Reservation`, `DateRange`) in `model`.

### Where the effort went (the non-trivial parts)

- **Availability under finite inventory.** A reservation binds to a *specific*
  car. Booking asks "is there a car of this type with no overlapping active
  booking?" — reusing instances rather than decrementing a count. This makes
  cancel/return trivially correct: the window simply becomes free again.
- **Indexed for a real-sized fleet.** Cars are grouped by type
  (`Map<CarType, List<Car>>`) and each car's bookings live in their own list
  (`Map<Car, List<Reservation>>`). An availability check scans only *one car's*
  reservations, not the whole book — the difference between
  `O(carsOfType × totalReservations)` and `O(carsOfType × bookingsPerCar)`. At
  ~5000 cars this is what keeps `reserve` fast. Next lever (documented, not
  built): keep each car's bookings sorted by start and binary-search, or an
  interval tree, for `O(log k)` overlap.
- **Half-open intervals.** `[start, end)` means a rental ending at 10:00 and one
  starting at 10:00 don't clash — the hand-over case a real desk expects. This
  boundary is tested explicitly (`backToBackReservationsBothSucceed`,
  `touchingRangesDoNotOverlap`).
- **Deterministic time.** The "no bookings in the past" rule needs "now", so a
  `Clock` is injected — real code uses the system clock, tests pin it.

## Requirements → tests

| Requirement | Test |
|-------------|------|
| Reserve a car of a given type, date/time and N days | `reservesEachCarType` |
| Three car types | `CarType` enum + `reservesEachCarType` |
| Inventory is limited | `exhaustsInventoryWhenAllCarsOfTypeAreBookedForTheWindow`, `carTypesHaveIndependentInventory` |
| Overlap correctness | `DateRangeTest`, `overlappingRequestOnSingleCarFails`, `sameCarReusedForNonOverlappingWindows` |
| Lifecycle | `cancellingFreesTheCarForRebooking`, `returningACarBehavesLikeCancel` |
| Robustness | `rejectsNonPositiveDays`, `rejectsStartInThePast`, `rejectsNullArguments` |

## Deliberate limitations / tradeoffs

- **Not thread-safe.** `reserve` does check-then-act, so two concurrent callers
  could both take the last car. Documented in `CarRentalService`; a production
  version would synchronise per car-type or rely on optimistic locking / a DB
  uniqueness constraint on the booked interval. Kept single-threaded to stay in
  scope and keep the availability logic legible.
- **In-memory only.** No persistence; the fleet and reservations live in the
  service instance. A `ReservationRepository` seam would slot in behind the
  service without touching the domain.
- **Pricing intentionally omitted.** It is a clean extension point: a
  `PricingStrategy` (type + days → money) injected into the service and called
  from `reserve`, leaving this class closed for modification. Left as a note
  rather than built, per the ~2h / depth-over-breadth guidance.
- **Days granularity.** Duration is whole days per the brief; `DateRange` itself
  is instant-precise, so finer granularity is a small change if needed.
