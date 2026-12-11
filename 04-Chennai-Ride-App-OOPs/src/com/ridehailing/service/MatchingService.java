package com.ridehailing.service;

import com.ridehailing.exception.CaptainBusyException;
import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.exception.NoCaptainAvailableException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.CancellationReason;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.CaptainStatus;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class MatchingService {

    public static final double MAX_MATCH_RADIUS_KM = 7.5;
    public static final int MAX_REJECTIONS = 3;

    private final CaptainService captainService;

    public MatchingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService);
    }

    public String ineligibilityReason(Captain captain, RideRequest request,
                                      LocalDateTime now, String rideId) {
        if (captain.getStatus() == CaptainStatus.KYC_PENDING) {
            return "KYC pending";
        }
        if (captain.getStatus() == CaptainStatus.OFFLINE) {
            return "offline";
        }
        if (!captain.getStatus().canReceiveOffers()) {
            return "busy (" + captain.getStatus() + ")";
        }
        if (captain.getFreeSince().isAfter(now)) {
            return "not free until " + captain.getFreeSince();
        }
        if (captain.getVehicle().getType() != request.getVehicleType()) {
            return "wrong vehicle (" + captain.getVehicle().getType().getDisplayName() + ")";
        }
        double distKm = captain.getLocation().distanceTo(request.getPickup());
        if (distKm > MAX_MATCH_RADIUS_KM) {
            return String.format("too far (%.1f km at %s)", distKm, captain.getLocation().getName());
        }
        if (request.getPaymentMethod() == PaymentMethod.CASH && captain.isBlockedForCash()) {
            return "blocked for cash rides (owes " + captain.getDuesOwed() + ")";
        }
        return null;
    }

    public int countFreeCaptainsNear(Location pickup, VehicleType type, LocalDateTime now) {
        return (int) captainService.getAll().stream()
                .filter(c -> c.getStatus().canReceiveOffers())
                .filter(c -> !c.getFreeSince().isAfter(now))
                .filter(c -> c.getVehicle().getType() == type)
                .filter(c -> c.getLocation().isWithinKm(pickup, MAX_MATCH_RADIUS_KM))
                .count();
    }

    public List<String> dispatch(Ride ride, LocalDateTime now)
            throws NoCaptainAvailableException, InvalidRideStatusException {
        RideRequest req = ride.getRequest();
        double tripKm = req.getPickup().distanceTo(req.getDrop());

        List<Captain> candidates = captainService.getAll().stream()
                .filter(c -> !ride.isCaptainExcluded(c.getId()))
                .filter(c -> ineligibilityReason(c, req, now, ride.getId()) == null)
                .sorted(Comparator
                        .comparingDouble((Captain c) -> c.getLocation().distanceTo(req.getPickup()))
                        .thenComparing(Captain::getId))
                .toList();

        List<String> offerLog = new ArrayList<>();
        int rejections = 0;

        for (Captain captain : candidates) {
            captain.recordOfferReceived();
            double pickupKm = captain.getLocation().distanceTo(req.getPickup());
            if (tripKm > captain.getMaxPreferredTripKm()) {
                rejections++;
                ride.markCaptainExcluded(captain.getId());
                offerLog.add(String.format("Offered %s (%s, %.2f km away) -> REJECTED (trip %.1f km > max %.1f km)",
                        captain.getId(), captain.getName(), pickupKm, tripKm, captain.getMaxPreferredTripKm()));
                if (rejections >= MAX_REJECTIONS) {
                    break;
                }
                continue;
            }

            try {
                boolean peak = SimulatedClock.isPeakHour(now);
                boolean congested = com.ridehailing.model.common.ServiceArea.isCongested(req.getPickup());
                long etaMinutes = captain.getVehicle().travelMinutes(pickupKm, peak, congested);
                captain.acceptRide(ride.getId(), now);
                ride.assignCaptain(captain, now, now.plusMinutes(etaMinutes));
                offerLog.add(String.format("Offered %s (%s, %.2f km away) -> ACCEPTED (ETA %d min)",
                        captain.getId(), captain.getName(), pickupKm, etaMinutes));
                return offerLog;
            } catch (CaptainBusyException ex) {
                offerLog.add("Offered " + captain.getId() + " -> SKIPPED (" + ex.getMessage() + ")");
            }
        }

        ride.cancel(CancellationReason.NO_CAPTAIN_AVAILABLE,
                CancellationReason.Party.SYSTEM,
                com.ridehailing.model.common.Money.ZERO,
                now);
        throw new NoCaptainAvailableException("No eligible captain available for " + ride.getId());
    }
}
