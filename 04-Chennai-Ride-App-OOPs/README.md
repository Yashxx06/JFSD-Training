# Chennai Ride App — Core Java OOPs Assignment

Core Java 17 object-oriented ride-hailing engine for Chennai (**Bike**, **Auto**, **CabEconomy**, **CabPremium**) with deterministic simulation (`SimulatedClock`, seeded `Random`), immutable `BigDecimal` money arithmetic, guarded state transitions, matching, fare receipts, polymorphic payments/notifications, balanced earnings ledger, and automated self-checks.

## How to Compile and Run

Requires **JDK 17+** (no external libraries or frameworks).

```bash
# Linux / macOS
chmod +x build.sh
./build.sh
```

```bat
:: Windows
build.bat
```

Or manually:
```bash
javac --release 17 -d out $(find src -name "*.java")
java -cp out com.ridehailing.check.SelfCheck
java -cp out com.ridehailing.app.ChennaiRideApp
```

## OOPs Concepts Map

| Concept | Where It Appears |
|---|---|
| **Encapsulation** | `private` fields across all domain classes; `Ride` has no `setStatus()` — transitions only via `assignCaptain()`, `markArrived()`, `start()`, `complete()`, `cancel()` |
| **Abstraction (abstract class)** | `User`, `Vehicle`, `Cab` |
| **Abstraction (interface)** | `Payable`, `Notifier` |
| **Hierarchical inheritance** | `User` → `Customer`, `Captain`; `Vehicle` → `Bike`, `Auto`, `Cab` |
| **Multilevel inheritance** | `Vehicle` → `Cab` → `CabEconomy`, `CabPremium` |
| **Runtime polymorphism** | `Vehicle.calculateBaseFare()` (`final` template) calls overridden `baseFare()`, `perKmRate()`, `perMinuteRate()`, `minimumFare()` |
| **Dynamic dispatch** | `PaymentService.process(Payable, Money)` invokes `payable.pay(amount)` and `RideService` iterates `List<Notifier>` without `instanceof` |
| **Method overloading** | Overloaded constructors (`this(...)` chaining in `Captain`, `Customer`, `Vehicle`) and 3 overloaded `RideService.bookRide(...)` methods |
| **Composition** | `Captain` owns a `final Vehicle` |
| **Aggregation** | `Ride` references `Customer` and `Captain` |
| **Immutability / Value objects** | `Money`, `Location`, `FareReceipt`, `FareEstimate`, `TimelineEntry` |
| **Enums with fields & methods** | `VehicleType`, `RideStatus`, `CaptainStatus`, `CancellationReason`, `PaymentMethod`, `PaymentStatus` |
| **`static` members** | ID counters (`Customer`, `Captain`, `Ride`), `GST_PERCENT`, `COMMISSION_PERCENT`, `DayEarnings` static nested class |
| **`final` keyword** | `final` classes (`Money`, `Location`, `Bike`, `Auto`, `CabEconomy`, `CabPremium`), `final` `User.equals`/`hashCode`, `Vehicle.calculateBaseFare` |
| **Custom exceptions** | Checked `RideHailingException` hierarchy (`InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`) |

## Checked vs Unchecked Exceptions

- **Checked (`RideHailingException` subclasses):** Business outcomes callers must handle explicitly (e.g., no captains available, insufficient wallet balance, wrong OTP, ride already active).
- **Unchecked (`IllegalArgumentException` / `IllegalStateException`):** Programming contract violations (negative money, invalid TN number plate, null arguments, double-spending a single-use `Payable`).
