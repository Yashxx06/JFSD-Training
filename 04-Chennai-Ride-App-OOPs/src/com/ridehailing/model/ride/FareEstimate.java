package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.vehicle.VehicleType;

import java.util.Objects;

public final class FareEstimate {
    private final VehicleType vehicleType;
    private final double distanceKm;
    private final long etaMinutes;
    private final double surgeMultiplier;
    private final Money estimatedTotal;

    public FareEstimate(VehicleType vehicleType, double distanceKm, long etaMinutes,
                        double surgeMultiplier, Money estimatedTotal) {
        this.vehicleType = Objects.requireNonNull(vehicleType);
        this.distanceKm = distanceKm;
        this.etaMinutes = etaMinutes;
        this.surgeMultiplier = surgeMultiplier;
        this.estimatedTotal = Objects.requireNonNull(estimatedTotal);
    }

    public VehicleType getVehicleType() { return vehicleType; }
    public double getDistanceKm() { return distanceKm; }
    public long getEtaMinutes() { return etaMinutes; }
    public double getSurgeMultiplier() { return surgeMultiplier; }
    public Money getEstimatedTotal() { return estimatedTotal; }

    @Override
    public String toString() {
        return String.format("%-12s | %5.2f km | ETA %2d min | Surge %.1fx | Est. %s",
                vehicleType.getDisplayName(), distanceKm, etaMinutes, surgeMultiplier, estimatedTotal);
    }
}
