package com.ridehailing.service;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.common.ServiceArea;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.model.vehicle.Vehicle;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.time.SimulatedClock;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class FareService {

    public static final String COUPON_FIRSTRIDE = "FIRSTRIDE";
    private static final Money FIRSTRIDE_DISCOUNT = Money.of(50);
    private static final Money FIRSTRIDE_MIN_TRIP = Money.of(100);

    private static final Map<VehicleType, Vehicle> SAMPLE_VEHICLES = Map.of(
            VehicleType.BIKE, new Bike("TN-01-AA-0001", "Sample Bike"),
            VehicleType.AUTO, new Auto("TN-01-AA-0002", "Sample Auto"),
            VehicleType.CAB_ECONOMY, new CabEconomy("TN-01-AA-0003", "Sample Economy"),
            VehicleType.CAB_PREMIUM, new CabPremium("TN-01-AA-0004", "Sample Premium")
    );

    public Vehicle sampleVehicle(VehicleType type) {
        return SAMPLE_VEHICLES.get(type);
    }

    public double calculateSurge(LocalDateTime time, Location pickup,
                                 int openRequestsNearPickup, int freeCaptainsNearPickup) {
        double surge = 1.0;
        if (SimulatedClock.isPeakHour(time)) {
            surge += 0.1;
            if (ServiceArea.isHotspot(pickup)) {
                surge += 0.3;
            }
        }
        int demand = openRequestsNearPickup + 1;
        int supply = freeCaptainsNearPickup;
        if (supply == 0) {
            surge += 0.5;
        } else if (demand > supply) {
            surge += 0.25 * (demand - supply) / supply;
        }
        BigDecimal rounded = BigDecimal.valueOf(surge).setScale(1, RoundingMode.HALF_UP);
        return Math.min(2.0, rounded.doubleValue());
    }

    public FareEstimate estimate(VehicleType type, Location pickup, Location drop,
                                 LocalDateTime time, int openRequests, int freeCaptains) {
        Vehicle vehicle = sampleVehicle(type);
        double km = pickup.distanceTo(drop);
        boolean peak = SimulatedClock.isPeakHour(time);
        boolean congested = ServiceArea.isCongested(pickup) || ServiceArea.isCongested(drop);
        long minutes = vehicle.travelMinutes(km, peak, congested);
        double surge = calculateSurge(time, pickup, openRequests, freeCaptains);
        boolean night = SimulatedClock.isNightHour(time);
        FareReceipt preview = buildReceipt(vehicle, km, minutes, 0, surge, night, null, List.of());
        return new FareEstimate(type, km, minutes, surge, preview.getTotal());
    }

    public List<FareEstimate> estimateAll(Location pickup, Location drop, LocalDateTime time,
                                          int openRequests, Map<VehicleType, Integer> freeCountsByType) {
        List<FareEstimate> list = new ArrayList<>();
        for (VehicleType type : VehicleType.values()) {
            int free = freeCountsByType.getOrDefault(type, 0);
            list.add(estimate(type, pickup, drop, time, openRequests, free));
        }
        return list;
    }

    public boolean isKnownCoupon(String couponCode) {
        return couponCode != null && COUPON_FIRSTRIDE.equalsIgnoreCase(couponCode.trim());
    }

    public FareReceipt buildReceipt(Vehicle vehicle,
                                    double distanceKm,
                                    long minutes,
                                    long waitingMinutes,
                                    double surge,
                                    boolean nightRide,
                                    String couponCode,
                                    List<OutstandingFee> previousFees) {
        Money fareBeforeSurge = vehicle.calculateBaseFare(distanceKm, minutes);
        Money waitingCharge = waitingMinutes > 3 ? Money.of(waitingMinutes - 3) : Money.ZERO;
        Money surgeCharge = fareBeforeSurge.times(surge - 1.0);
        Money nightCharge = nightRide
                ? fareBeforeSurge.plus(surgeCharge).percent(20)
                : Money.ZERO;

        Money tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);

        Money discount = Money.ZERO;
        if (couponCode != null && !couponCode.isBlank()
                && COUPON_FIRSTRIDE.equals(couponCode.trim().toUpperCase(Locale.ROOT))) {
            if (!tripFare.isLessThan(FIRSTRIDE_MIN_TRIP)) {
                Money floor = vehicle.minimumFare();
                Money maxAllowedDiscount = tripFare.isGreaterThan(floor)
                        ? tripFare.minus(floor)
                        : Money.ZERO;
                discount = Money.min(FIRSTRIDE_DISCOUNT, maxAllowedDiscount);
            }
        }

        return new FareReceipt(fareBeforeSurge, waitingCharge, surgeCharge, nightCharge, discount, previousFees);
    }
}
