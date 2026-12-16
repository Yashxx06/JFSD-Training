package com.ridehailing.service;

import com.ridehailing.exception.InvalidRideStatusException;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class RatingService {

    private final CaptainService captainService;

    public RatingService(CaptainService captainService) {
        this.captainService = Objects.requireNonNull(captainService);
    }

    public void rateCaptain(Ride ride, int stars) throws InvalidRideStatusException {
        ride.markCaptainRated();
        ride.getCaptain().receiveRating(stars);
    }

    public void rateCustomer(Ride ride, int stars) throws InvalidRideStatusException {
        ride.markCustomerRated();
        ride.getRequest().getCustomer().receiveRating(stars);
    }

    public List<Captain> leaderboard() {
        Comparator<Captain> byAverageDescThenCountDescThenId = Comparator
                .comparingDouble(Captain::getAverageRating).reversed()
                .thenComparing(Comparator.comparingInt(Captain::getRatingCount).reversed())
                .thenComparing(Captain::getId);

        return captainService.getAll().stream()
                .filter(c -> c.getRatingCount() > 0)
                .sorted(byAverageDescThenCountDescThenId)
                .toList();
    }

    public List<Captain> flaggedCaptains() {
        return captainService.getAll().stream()
                .filter(Captain::isFlagged)
                .toList();
    }
}
