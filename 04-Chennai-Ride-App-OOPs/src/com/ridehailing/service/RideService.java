package com.ridehailing.service;

import com.ridehailing.exception.ActiveRideExistsException;
import com.ridehailing.exception.InvalidBookingException;
import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.exception.OutOfServiceAreaException;
import com.ridehailing.exception.PaymentPendingException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.user.User;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.Notifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.time.SimulatedClock;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

public final class RideService {

    private static final double MIN_TRIP_KM = 0.5;
    private static final double MAX_TRIP_KM = 60.0;
    private static final double MAX_CUSTOMER_PICKUP_KM = 1.0;

    private final SimulatedClock clock;
    private final Random random;
    private final FareService fareService;
    private final MatchingService matchingService;
    private final PaymentService paymentService;
    private final EarningsService earningsService;
    private final List<Notifier> notifiers;
    private final List<Ride> allRides = new ArrayList<>();
    private boolean bankUpiOutage;

    public RideService(SimulatedClock clock,
                       Random random,
                       FareService fareService,
                       MatchingService matchingService,
                       PaymentService paymentService,
                       EarningsService earningsService,
                       List<Notifier> notifiers) {
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
        this.fareService = Objects.requireNonNull(fareService);
        this.matchingService = Objects.requireNonNull(matchingService);
        this.paymentService = Objects.requireNonNull(paymentService);
        this.earningsService = Objects.requireNonNull(earningsService);
        this.notifiers = List.copyOf(Objects.requireNonNull(notifiers));
    }

    public void setBankUpiOutage(boolean bankUpiOutage) {
        this.bankUpiOutage = bankUpiOutage;
    }

    public List<FareEstimate> getEstimates(Location pickup, Location drop) throws OutOfServiceAreaException {
        ServiceArea.validateInside(pickup, "Pickup");
        ServiceArea.validateInside(drop, "Drop");
        LocalDateTime now = clock.now();
        int openNearPickup = (int) allRides.stream()
                .filter(r -> r.getStatus() == RideStatus.REQUESTED)
                .filter(r -> r.getRequest().getPickup().isWithinKm(pickup, 3.0))
                .count();
        Map<VehicleType, Integer> freeCounts = new EnumMap<>(VehicleType.class);
        for (VehicleType t : VehicleType.values()) {
            freeCounts.put(t, matchingService.countFreeCaptainsNear(pickup, t, now));
        }
        return fareService.estimateAll(pickup, drop, now, openNearPickup, freeCounts);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, PaymentMethod.CASH, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers,
                         PaymentMethod paymentMethod) throws RideHailingException {
        return bookRide(customer, pickup, drop, vehicleType, passengers, paymentMethod, null);
    }

    public Ride bookRide(Customer customer, Location pickup, Location drop,
                         VehicleType vehicleType, int passengers,
                         PaymentMethod paymentMethod, String couponCode) throws RideHailingException {
        ServiceArea.validateInside(pickup, "Pickup");
        ServiceArea.validateInside(drop, "Drop");

        double km = pickup.distanceTo(drop);
        if (km < MIN_TRIP_KM || km > MAX_TRIP_KM) {
            throw new InvalidBookingException(
                    String.format("Trip distance %.2f km must be between %.1f and %.1f km", km, MIN_TRIP_KM, MAX_TRIP_KM));
        }

        boolean hasActive = customer.getRideHistory().stream()
                .anyMatch(r -> r.getStatus().isActive());
        if (hasActive) {
            throw new ActiveRideExistsException("Customer " + customer.getId() + " already has an active ride");
        }

        boolean hasPaymentPending = customer.getRideHistory().stream()
                .anyMatch(r -> r.getStatus() == RideStatus.PAYMENT_PENDING);
        if (hasPaymentPending) {
            throw new PaymentPendingException("Customer " + customer.getId() + " has a ride in PAYMENT_PENDING");
        }

        if (!vehicleType.canCarry(passengers)) {
            throw new InvalidBookingException(
                    passengers + " passengers exceed " + vehicleType.getDisplayName()
                            + " seat capacity (" + vehicleType.getSeatCapacity() + ")");
        }

        if (!customer.getLocation().isWithinKm(pickup, MAX_CUSTOMER_PICKUP_KM)) {
            throw new InvalidBookingException("Pickup is more than 1.0 km from customer's current location");
        }

        if (couponCode != null && !couponCode.isBlank()) {
            if (!fareService.isKnownCoupon(couponCode)) {
                throw new InvalidBookingException("Unknown coupon code: " + couponCode);
            }
            if (customer.hasUsedCoupon(couponCode)) {
                throw new InvalidBookingException("Coupon already used by customer: " + couponCode);
            }
        }

        LocalDateTime now = clock.now();
        int openRequests = (int) allRides.stream()
                .filter(r -> r.getStatus() == RideStatus.REQUESTED)
                .filter(r -> r.getRequest().getPickup().isWithinKm(pickup, 3.0))
                .count();
        int freeCaptains = matchingService.countFreeCaptainsNear(pickup, vehicleType, now);
        FareEstimate estimate = fareService.estimate(vehicleType, pickup, drop, now, openRequests, freeCaptains);
        String otp = String.format("%04d", random.nextInt(10000));

        RideRequest req = new RideRequest(customer, pickup, drop, vehicleType, passengers, paymentMethod, couponCode, now);
        Ride ride = new Ride(req, otp, estimate.getSurgeMultiplier(), estimate);
        customer.recordRide(ride);
        allRides.add(ride);
        sendNotification(customer, RideEvent.RIDE_REQUESTED, "Ride " + ride.getId() + " requested");
        return ride;
    }

    public List<String> dispatch(Ride ride) throws NoCaptainAvailableException, InvalidRideStatusException {
        List<String> log = matchingService.dispatch(ride, clock.now());
        sendNotification(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ASSIGNED,
                "Captain " + ride.getCaptain().getName() + " assigned for " + ride.getId());
        sendNotification(ride.getCaptain(), RideEvent.CAPTAIN_ASSIGNED,
                "Assigned to " + ride.getId() + " at " + ride.getRequest().getPickup().getName());
        return log;
    }

    public void captainArrives(Ride ride) throws InvalidRideStatusException {
        ride.getCaptain().reachPickup(ride.getRequest().getPickup());
        ride.markArrived(clock.now());
        sendNotification(ride.getRequest().getCustomer(), RideEvent.CAPTAIN_ARRIVED,
                "Captain arrived for " + ride.getId());
    }

    public void startRide(Ride ride, String enteredOtp) throws InvalidRideStatusException, InvalidOtpException {
        LocalDateTime now = clock.now();
        double remainingKm = ride.getRequest().getPickup().distanceTo(ride.getCurrentDrop());
        boolean peak = SimulatedClock.isPeakHour(now);
        boolean congested = ServiceArea.isCongested(ride.getRequest().getPickup())
                || ServiceArea.isCongested(ride.getCurrentDrop());
        long tripMinutes = ride.getCaptain().getVehicle().travelMinutes(remainingKm, peak, congested);

        try {
            ride.start(enteredOtp, now, tripMinutes);
            sendNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_STARTED,
                    "Trip started for " + ride.getId());
        } catch (InvalidOtpException ex) {
            if (ride.getStatus() == RideStatus.CANCELLED) {
                ride.getCaptain().releaseCancelledOffer(now);
                sendNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                        ride.getId() + " cancelled due to 3 wrong OTP attempts");
            }
            throw ex;
        }
    }

    public void changeDestination(Ride ride, Location newDrop)
            throws OutOfServiceAreaException, InvalidRideStatusException {
        ServiceArea.validateInside(newDrop, "New drop");
        LocalDateTime now = clock.now();
        double estRemainingKm = ride.getRequest().getPickup().distanceTo(newDrop) * 0.6;
        long remainingMinutes = ride.getCaptain().getVehicle().travelMinutes(
                Math.max(1.0, estRemainingKm),
                SimulatedClock.isPeakHour(now),
                ServiceArea.isCongested(newDrop));
        ride.changeDestination(newDrop, now, remainingMinutes);
    }

    public void endEarly(Ride ride) throws InvalidRideStatusException {
        ride.endEarly(clock.now());
    }

    public FareReceipt finishAndPay(Ride ride) throws RideHailingException {
        LocalDateTime now = clock.now();
        if (ride.getStatus() == RideStatus.IN_PROGRESS && ride.actualDistanceKm() == 0.0) {
            ride.reachDestination(now);
        }

        Customer customer = ride.getRequest().getCustomer();
        List<OutstandingFee> prevFees = customer.consumeOutstandingFees();
        boolean night = SimulatedClock.isNightHour(ride.getStartedAt());
        FareReceipt receipt = fareService.buildReceipt(
                ride.getCaptain().getVehicle(),
                ride.actualDistanceKm(),
                ride.getActualTripMinutes(),
                ride.getWaitingMinutes(),
                ride.getLockedSurge(),
                night,
                ride.getRequest().getCouponCode(),
                prevFees
        );
        ride.attachReceipt(receipt);
        customer.updateLocation(ride.getCurrentDrop());

        return attemptPayment(ride, ride.getRequest().getPaymentMethod(), prevFees);
    }

    public FareReceipt retryPayment(Ride ride, PaymentMethod method) throws RideHailingException {
        if (ride.getStatus() != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Retry only allowed when status is PAYMENT_PENDING");
        }
        return attemptPayment(ride, method, ride.getReceipt().getPreviousFeeItems());
    }

    private FareReceipt attemptPayment(Ride ride, PaymentMethod method, List<OutstandingFee> prevFees)
            throws RideHailingException {
        LocalDateTime now = clock.now();
        Customer customer = ride.getRequest().getCustomer();
        Captain captain = ride.getCaptain();
        FareReceipt receipt = ride.getReceipt();
        Payable payable = paymentService.createPayment(method, customer, captain, bankUpiOutage, random);

        try {
            PaymentStatus status = paymentService.process(payable, receipt.getTotal());
            if (status == PaymentStatus.SUCCESS) {
                if (ride.getRequest().getCouponCode() != null && receipt.getCouponDiscount().isGreaterThan(Money.ZERO)) {
                    customer.markCouponUsed(ride.getRequest().getCouponCode());
                }
                ride.complete(method, now);
                if (captain.getStatus() == com.ridehailing.model.user.CaptainStatus.ON_RIDE) {
                    captain.finishRide(ride.getCurrentDrop(), now);
                }
                earningsService.recordPayment(captain, clock.today(), receipt, method);
                sendNotification(customer, RideEvent.PAYMENT_SUCCESS, payable.resultMessage());
                sendNotification(customer, RideEvent.RIDE_COMPLETED, "Ride " + ride.getId() + " completed");
                sendNotification(captain, RideEvent.RIDE_COMPLETED, "Ride " + ride.getId() + " completed");
                return receipt;
            }
            return handlePaymentFailure(ride, customer, captain, prevFees, payable.resultMessage(), now);
        } catch (RideHailingException ex) {
            handlePaymentFailure(ride, customer, captain, prevFees, ex.getMessage(), now);
            throw ex;
        }
    }

    private FareReceipt handlePaymentFailure(Ride ride, Customer customer, Captain captain,
                                             List<OutstandingFee> prevFees, String reason, LocalDateTime now)
            throws InvalidRideStatusException {
        for (OutstandingFee fee : prevFees) {
            customer.addOutstandingFee(fee);
        }
        ride.markPaymentPending(now, reason);
        if (captain.getStatus() == com.ridehailing.model.user.CaptainStatus.ON_RIDE) {
            captain.finishRide(ride.getCurrentDrop(), now);
        }
        sendNotification(customer, RideEvent.PAYMENT_FAILED, "Payment failed for " + ride.getId() + ": " + reason);
        return ride.getReceipt();
    }

    public Money cancelByCustomer(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        Money fee = Money.ZERO;
        if (ride.getStatus() == RideStatus.CAPTAIN_ARRIVED) {
            fee = ride.getRequest().getVehicleType().getLateCancelFee();
        } else if (ride.getStatus() == RideStatus.CAPTAIN_ASSIGNED) {
            long mins = Duration.between(ride.getAssignedAt(), now).toMinutes();
            if (mins > 2) {
                fee = ride.getRequest().getVehicleType().getLateCancelFee();
            }
        }
        Captain assigned = ride.getCaptain();
        ride.cancel(CancellationReason.CUSTOMER_CHANGED_PLANS, CancellationReason.Party.CUSTOMER, fee, now);
        if (assigned != null) {
            if (fee.isGreaterThan(Money.ZERO)) {
                ride.getRequest().getCustomer().addOutstandingFee(
                        new OutstandingFee(ride.getId(), assigned, fee, "Late cancellation fee"));
            }
            assigned.releaseCancelledOffer(now);
        }
        sendNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled (fee: " + fee + ")");
        return fee;
    }

    public Money markCustomerNoShow(Ride ride) throws InvalidRideStatusException {
        LocalDateTime now = clock.now();
        if (ride.getStatus() != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("No-show applies only after captain arrives");
        }
        long waited = Duration.between(ride.getArrivedAt(), now).toMinutes();
        if (waited < 5) {
            throw new InvalidRideStatusException("Captain must wait at least 5 minutes before marking no-show");
        }
        Money fee = ride.getRequest().getVehicleType().getNoShowFee();
        Captain captain = ride.getCaptain();
        ride.cancel(CancellationReason.CUSTOMER_NO_SHOW, CancellationReason.Party.CAPTAIN, fee, now);
        ride.getRequest().getCustomer().addOutstandingFee(
                new OutstandingFee(ride.getId(), captain, fee, "No-show fee"));
        captain.releaseCancelledOffer(now);
        sendNotification(ride.getRequest().getCustomer(), RideEvent.RIDE_CANCELLED,
                "Ride " + ride.getId() + " cancelled (no-show fee: " + fee + ")");
        return fee;
    }

    public List<String> cancelByCaptainAndRematch(Ride ride)
            throws InvalidRideStatusException, NoCaptainAvailableException {
        LocalDateTime now = clock.now();
        Captain oldCaptain = ride.getCaptain();
        ride.reopenForMatching(oldCaptain, now);
        oldCaptain.releaseCancelledOffer(now);
        return dispatch(ride);
    }

    private void sendNotification(User recipient, RideEvent event, String message) {
        for (Notifier notifier : notifiers) {
            notifier.notify(recipient, event, message);
        }
    }
}
