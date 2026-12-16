package com.ridehailing.model.user;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.Vehicle;

import java.time.LocalDateTime;
import java.util.Objects;

public final class Captain extends User {

    private static int nextCaptainSeq = 2001;
    public static final Money CASH_DUES_LIMIT = Money.of(500);

    private final Vehicle vehicle;
    private CaptainStatus status;
    private final double maxPreferredTripKm;
    private Money duesOwed;
    private LocalDateTime freeSince;
    private String currentRideId;
    private int offersReceived;
    private int offersAccepted;

    public Captain(String name, String phone, Location location, Vehicle vehicle) {
        this(name, phone, location, vehicle, 60.0);
    }

    public Captain(String name, String phone, Location location, Vehicle vehicle, double maxPreferredTripKm) {
        this(name, phone, location, vehicle, maxPreferredTripKm, 0, 0, Money.ZERO, false);
    }

    public Captain(String name, String phone, Location location, Vehicle vehicle,
                   double maxPreferredTripKm, int ratingCount, int ratingTotal,
                   Money openingDues, boolean kycVerified) {
        super("CAP-" + (nextCaptainSeq++), name, phone, location, ratingCount, ratingTotal);
        if (maxPreferredTripKm <= 0) {
            throw new IllegalArgumentException("Max preferred trip km must be positive");
        }
        this.vehicle = Objects.requireNonNull(vehicle, "Vehicle cannot be null");
        this.maxPreferredTripKm = maxPreferredTripKm;
        this.duesOwed = Objects.requireNonNull(openingDues, "Opening dues cannot be null");
        this.status = kycVerified ? CaptainStatus.OFFLINE : CaptainStatus.KYC_PENDING;
        this.freeSince = LocalDateTime.MIN;
    }

    @Override
    public String getRole() {
        return "CAPTAIN";
    }

    public Vehicle getVehicle() { return vehicle; }
    public CaptainStatus getStatus() { return status; }
    public double getMaxPreferredTripKm() { return maxPreferredTripKm; }
    public Money getDuesOwed() { return duesOwed; }
    public LocalDateTime getFreeSince() { return freeSince; }
    public String getCurrentRideId() { return currentRideId; }
    public int getOffersReceived() { return offersReceived; }
    public int getOffersAccepted() { return offersAccepted; }

    public void verifyKyc() {
        if (status != CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("KYC can only be verified from KYC_PENDING");
        }
        status = CaptainStatus.OFFLINE;
    }

    public void goOnline(Location location, LocalDateTime time) throws CaptainNotEligibleException {
        Objects.requireNonNull(time, "Time cannot be null");
        if (status == CaptainStatus.KYC_PENDING) {
            throw new CaptainNotEligibleException("Captain " + getId() + " cannot go online before KYC verification");
        }
        if (status != CaptainStatus.OFFLINE) {
            throw new CaptainNotEligibleException("Captain " + getId() + " must be OFFLINE to go online (current: " + status + ")");
        }
        moveTo(location);
        this.freeSince = time;
        this.status = CaptainStatus.AVAILABLE;
    }

    public void goOffline() throws CaptainBusyException {
        if (status == CaptainStatus.ON_RIDE) {
            throw new CaptainBusyException("Captain " + getId() + " cannot go offline while on ride " + currentRideId);
        }
        if (status == CaptainStatus.KYC_PENDING) {
            throw new IllegalStateException("Captain " + getId() + " has not completed KYC");
        }
        this.status = CaptainStatus.OFFLINE;
    }

    public void recordOfferReceived() {
        this.offersReceived++;
    }

    public void acceptRide(String rideId, LocalDateTime time) throws CaptainBusyException {
        if (status != CaptainStatus.AVAILABLE) {
            throw new CaptainBusyException("Captain " + getId() + " is not AVAILABLE (status: " + status + ")");
        }
        this.status = CaptainStatus.ON_RIDE;
        this.currentRideId = Objects.requireNonNull(rideId, "Ride id cannot be null");
        this.offersAccepted++;
    }

    public void reachPickup(Location pickupLocation) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to reach pickup");
        }
        moveTo(pickupLocation);
    }

    public void finishRide(Location dropLocation, LocalDateTime time) {
        if (status != CaptainStatus.ON_RIDE) {
            throw new IllegalStateException("Captain must be ON_RIDE to finish ride");
        }
        moveTo(dropLocation);
        this.status = CaptainStatus.AVAILABLE;
        this.currentRideId = null;
        this.freeSince = Objects.requireNonNull(time, "Drop time cannot be null");
    }

    public void releaseCancelledOffer(LocalDateTime time) {
        if (status == CaptainStatus.ON_RIDE) {
            this.status = CaptainStatus.AVAILABLE;
            this.currentRideId = null;
            this.freeSince = time;
        }
    }

    public boolean isBlockedForCash() {
        return duesOwed.isGreaterThan(CASH_DUES_LIMIT);
    }

    public void addDues(Money amount) {
        this.duesOwed = this.duesOwed.plus(amount);
    }

    public void settleDues(Money payment) {
        if (payment.isGreaterThan(duesOwed)) {
            this.duesOwed = Money.ZERO;
        } else {
            this.duesOwed = this.duesOwed.minus(payment);
        }
    }

    public boolean isFlagged() {
        return getRatingCount() >= 5 && getAverageRating() < 4.0;
    }

    public int getAcceptanceRatePercent() {
        if (offersReceived == 0) {
            return 100;
        }
        return (offersAccepted * 100) / offersReceived;
    }
}
