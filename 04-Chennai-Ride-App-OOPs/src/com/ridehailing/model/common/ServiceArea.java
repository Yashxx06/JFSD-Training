package com.ridehailing.model.common;

import com.ridehailing.exception.OutOfServiceAreaException;

import java.util.List;
import java.util.Objects;

public final class ServiceArea {

    public static final double LAT_MIN = 12.80;
    public static final double LAT_MAX = 13.20;
    public static final double LON_MIN = 80.00;
    public static final double LON_MAX = 80.32;

    private static final List<Location> HOTSPOTS = List.of(
            ChennaiPlaces.CHENNAI_CENTRAL,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.CHENNAI_AIRPORT
    );

    private static final List<Location> CONGESTED_ZONES = List.of(
            ChennaiPlaces.T_NAGAR,
            ChennaiPlaces.KOYAMBEDU,
            ChennaiPlaces.PERUNGUDI,
            ChennaiPlaces.SHOLINGANALLUR
    );

    private ServiceArea() {
    }

    public static boolean contains(Location location) {
        Objects.requireNonNull(location, "Location cannot be null");
        return location.getLatitude() >= LAT_MIN
                && location.getLatitude() <= LAT_MAX
                && location.getLongitude() >= LON_MIN
                && location.getLongitude() <= LON_MAX;
    }

    public static void validateInside(Location location, String label) throws OutOfServiceAreaException {
        if (!contains(location)) {
            throw new OutOfServiceAreaException(label + " is outside Chennai Metro service area: " + location.getName());
        }
    }

    public static boolean isHotspot(Location location) {
        Objects.requireNonNull(location, "Location cannot be null");
        return HOTSPOTS.stream().anyMatch(h -> location.isWithinKm(h, 1.5));
    }

    public static boolean isCongested(Location location) {
        Objects.requireNonNull(location, "Location cannot be null");
        return CONGESTED_ZONES.stream().anyMatch(z -> location.isWithinKm(z, 3.0));
    }
}
