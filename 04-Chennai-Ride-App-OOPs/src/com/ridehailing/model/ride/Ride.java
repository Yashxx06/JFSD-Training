package com.ridehailing.model.ride;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class Ride {

    private static int nextRideSeq = 5001;

    private final String id;
    private final RideRequest request;
    private final String otp;
    private final double lockedSurge;
    private final FareEstimate fareEstimate;

    private RideStatus status;
    private Captain captain;
    private LocalDateTime assignedAt;
    private LocalDateTime expectedArrivalAt;
    private LocalDateTime arrivedAt;
    private LocalDateTime startedAt;
    private LocalDateTime expectedDropAt;
    private LocalDateTime completedAt;
    private Location currentDrop;
    private boolean destinationChanged;
    private double accumulatedDistanceKm;
    private Location currentLegStart;
    private long actualTripMinutes;
    private long waitingMinutes;
    private int failedOtpAttempts;
    private FareReceipt receipt;
    private PaymentMethod paidMethod;
    private CancellationReason cancellationReason;
    private Money cancellationFee = Money.ZERO;
    private boolean customerRated;
    private boolean captainRated;

    private final Set<String> excludedCaptainIds = new HashSet<>();
    private final List<TimelineEntry> timeline = new ArrayList<>();

    public Ride(RideRequest request, String otp, double lockedSurge, FareEstimate fareEstimate) {
        this.id = "RIDE-" + (nextRideSeq++);
        this.request = Objects.requireNonNull(request);
        this.otp = Objects.requireNonNull(otp);
        this.lockedSurge = lockedSurge;
        this.fareEstimate = Objects.requireNonNull(fareEstimate);
        this.status = RideStatus.REQUESTED;
        this.currentDrop = request.getDrop();
        this.currentLegStart = request.getPickup();
        timeline.add(new TimelineEntry(request.getRequestedAt(), RideStatus.REQUESTED,
                "Requested " + request.getVehicleType().getDisplayName()
                        + " from " + request.getPickup().getName()
                        + " to " + request.getDrop().getName()));
    }

    public String getId() { return id; }
    public RideRequest getRequest() { return request; }
    public double getLockedSurge() { return lockedSurge; }
    public FareEstimate getFareEstimate() { return fareEstimate; }
    public RideStatus getStatus() { return status; }
    public Captain getCaptain() { return captain; }
    public LocalDateTime getAssignedAt() { return assignedAt; }
    public LocalDateTime getArrivedAt() { return arrivedAt; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public Location getCurrentDrop() { return currentDrop; }
    public long getActualTripMinutes() { return actualTripMinutes; }
    public long getWaitingMinutes() { return waitingMinutes; }
    public FareReceipt getReceipt() { return receipt; }
    public PaymentMethod getPaidMethod() { return paidMethod; }
    public CancellationReason getCancellationReason() { return cancellationReason; }
    public Money getCancellationFee() { return cancellationFee; }
    public boolean isCustomerRated() { return customerRated; }
    public boolean isCaptainRated() { return captainRated; }

    public void markCaptainExcluded(String captainId) {
        excludedCaptainIds.add(captainId);
    }

    public boolean isCaptainExcluded(String captainId) {
        return excludedCaptainIds.contains(captainId);
    }

    public String revealOtpTo(Customer caller) {
        if (!request.getCustomer().equals(caller)) {
            throw new IllegalArgumentException("Only the ride's own customer may view the OTP");
        }
        return otp;
    }

    public void assignCaptain(Captain captain, LocalDateTime at, LocalDateTime eta) throws InvalidRideStatusException {
        if (status != RideStatus.REQUESTED) {
            throw new InvalidRideStatusException("Cannot assign captain when status is " + status);
        }
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            throw new IllegalArgumentException("Captain vehicle type does not match ride request");
        }
        this.captain = captain;
        this.assignedAt = at;
        this.expectedArrivalAt = eta;
        this.status = RideStatus.CAPTAIN_ASSIGNED;
        timeline.add(new TimelineEntry(at, status, "Assigned " + captain.getName() + " (" + captain.getVehicle().getRegistrationNumber() + ")"));
    }

    public void markArrived(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED) {
            throw new InvalidRideStatusException("Cannot mark arrived when status is " + status);
        }
        if (at.isBefore(expectedArrivalAt)) {
            throw new InvalidRideStatusException("Captain cannot arrive before ETA (" + expectedArrivalAt + ")");
        }
        if (!captain.getLocation().isWithinMeters(request.getPickup(), 100.0)) {
            throw new InvalidRideStatusException("Captain must be within 100 m of pickup location");
        }
        this.arrivedAt = at;
        this.status = RideStatus.CAPTAIN_ARRIVED;
        timeline.add(new TimelineEntry(at, status, "Captain arrived at " + request.getPickup().getName()));
    }

    public void start(String enteredOtp, LocalDateTime at, long expectedTripMinutes)
            throws InvalidRideStatusException, InvalidOtpException {
        if (status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot start ride when status is " + status);
        }
        if (!otp.equals(enteredOtp)) {
            failedOtpAttempts++;
            int left = Math.max(0, 3 - failedOtpAttempts);
            if (failedOtpAttempts >= 3) {
                this.status = RideStatus.CANCELLED;
                this.cancellationReason = CancellationReason.OTP_FAILED;
                this.cancellationFee = Money.ZERO;
                timeline.add(new TimelineEntry(at, RideStatus.CANCELLED, "Auto-cancelled after 3 wrong OTP attempts"));
                throw new InvalidOtpException("3 wrong OTP attempts; ride auto-cancelled", 0);
            }
            throw new InvalidOtpException("Incorrect OTP entered", left);
        }
        this.startedAt = at;
        this.waitingMinutes = Math.max(0L, Duration.between(arrivedAt, at).toMinutes());
        this.expectedDropAt = at.plusMinutes(expectedTripMinutes);
        this.actualTripMinutes = expectedTripMinutes;
        this.status = RideStatus.IN_PROGRESS;
        timeline.add(new TimelineEntry(at, status, "OTP verified; trip started (waited " + waitingMinutes + " min)"));
    }

    public void changeDestination(Location newDrop, LocalDateTime at, long remainingMinutes)
            throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Destination can only be changed IN_PROGRESS");
        }
        if (destinationChanged) {
            throw new InvalidRideStatusException("Destination can only be changed once per ride");
        }
        Location midPoint = currentPositionAt(at);
        this.accumulatedDistanceKm += currentLegStart.distanceTo(midPoint);
        this.currentLegStart = midPoint;
        this.currentDrop = Objects.requireNonNull(newDrop);
        this.destinationChanged = true;
        long elapsed = Math.max(1L, Duration.between(startedAt, at).toMinutes());
        this.actualTripMinutes = elapsed + remainingMinutes;
        this.expectedDropAt = at.plusMinutes(remainingMinutes);
        timeline.add(new TimelineEntry(at, status, "Destination changed near " + midPoint.getName() + " to " + newDrop.getName()));
    }

    public void endEarly(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot end early when status is " + status);
        }
        Location stopPoint = currentPositionAt(at);
        this.accumulatedDistanceKm += currentLegStart.distanceTo(stopPoint);
        this.currentLegStart = stopPoint;
        this.currentDrop = stopPoint;
        this.actualTripMinutes = Math.max(1L, Duration.between(startedAt, at).toMinutes());
        this.expectedDropAt = at;
        timeline.add(new TimelineEntry(at, status, "Ended early at " + stopPoint.getName()));
    }

    public void reachDestination(LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS) {
            throw new InvalidRideStatusException("Cannot reach destination when status is " + status);
        }
        if (at.isBefore(expectedDropAt)) {
            throw new InvalidRideStatusException("Cannot reach destination before expected drop time (" + expectedDropAt + ")");
        }
        this.accumulatedDistanceKm += currentLegStart.distanceTo(currentDrop);
        this.currentLegStart = currentDrop;
        timeline.add(new TimelineEntry(at, status, "Reached destination " + currentDrop.getName()));
    }

    public void attachReceipt(FareReceipt receipt) {
        this.receipt = Objects.requireNonNull(receipt);
    }

    public void markPaymentPending(LocalDateTime at, String reason) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot mark payment pending from " + status);
        }
        this.status = RideStatus.PAYMENT_PENDING;
        timeline.add(new TimelineEntry(at, status, "Payment pending: " + reason));
    }

    public void complete(PaymentMethod method, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.IN_PROGRESS && status != RideStatus.PAYMENT_PENDING) {
            throw new InvalidRideStatusException("Cannot complete ride from status " + status);
        }
        if (receipt == null) {
            throw new InvalidRideStatusException("Cannot complete ride without a FareReceipt");
        }
        this.paidMethod = Objects.requireNonNull(method);
        this.completedAt = Objects.requireNonNull(at);
        this.status = RideStatus.COMPLETED;
        timeline.add(new TimelineEntry(at, status, "Completed and paid " + receipt.getTotal() + " via " + method));
    }

    public void cancel(CancellationReason reason, CancellationReason.Party party, Money fee, LocalDateTime at)
            throws InvalidRideStatusException {
        if (!status.canBeCancelled()) {
            throw new InvalidRideStatusException("Ride in status " + status + " cannot be cancelled");
        }
        if (reason.getAllowedParty() != party) {
            throw new IllegalArgumentException(reason + " cannot be used by " + party);
        }
        this.cancellationReason = reason;
        this.cancellationFee = Objects.requireNonNull(fee);
        this.status = RideStatus.CANCELLED;
        timeline.add(new TimelineEntry(at, status, "Cancelled (" + reason + "), fee " + fee));
    }

    public void reopenForMatching(Captain cancellingCaptain, LocalDateTime at) throws InvalidRideStatusException {
        if (status != RideStatus.CAPTAIN_ASSIGNED && status != RideStatus.CAPTAIN_ARRIVED) {
            throw new InvalidRideStatusException("Cannot reopen ride from " + status);
        }
        markCaptainExcluded(cancellingCaptain.getId());
        this.captain = null;
        this.assignedAt = null;
        this.expectedArrivalAt = null;
        this.arrivedAt = null;
        this.status = RideStatus.REQUESTED;
        timeline.add(new TimelineEntry(at, status, "Captain " + cancellingCaptain.getName() + " cancelled; re-matching"));
    }

    public double actualDistanceKm() {
        return accumulatedDistanceKm;
    }

    public void markCustomerRated() throws InvalidRideStatusException {
        if (status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated");
        }
        if (customerRated) {
            throw new InvalidRideStatusException("Customer already rated this ride");
        }
        customerRated = true;
    }

    public void markCaptainRated() throws InvalidRideStatusException {
        if (status != RideStatus.COMPLETED) {
            throw new InvalidRideStatusException("Only COMPLETED rides can be rated");
        }
        if (captainRated) {
            throw new InvalidRideStatusException("Captain already rated this ride");
        }
        captainRated = true;
    }

    public List<TimelineEntry> getTimeline() {
        return Collections.unmodifiableList(timeline);
    }

    public String timelineAsText() {
        StringBuilder sb = new StringBuilder();
        for (TimelineEntry entry : timeline) {
            sb.append("  ").append(entry).append(System.lineSeparator());
        }
        return sb.toString();
    }

    private Location currentPositionAt(LocalDateTime at) {
        long totalLegMinutes = Math.max(1L, Duration.between(startedAt, expectedDropAt).toMinutes());
        long elapsedMinutes = Math.max(1L, Duration.between(startedAt, at).toMinutes());
        double fraction = Math.min(0.95, Math.max(0.1, (double) elapsedMinutes / totalLegMinutes));
        return currentLegStart.pointTowards(currentDrop, fraction, "Midpoint near " + currentDrop.getName());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Ride other)) return false;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
