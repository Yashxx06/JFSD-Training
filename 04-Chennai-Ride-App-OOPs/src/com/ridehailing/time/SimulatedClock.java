package com.ridehailing.time;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

public final class SimulatedClock {

    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime initialTime) {
        this.currentTime = Objects.requireNonNull(initialTime, "Initial time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public LocalDate today() {
        return currentTime.toLocalDate();
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot rewind simulated clock by negative minutes");
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void setTime(LocalDateTime newTime) {
        Objects.requireNonNull(newTime, "New time cannot be null");
        if (newTime.isBefore(this.currentTime)) {
            throw new IllegalArgumentException("Simulated clock cannot move backwards");
        }
        this.currentTime = newTime;
    }

    public static boolean isPeakHour(LocalDateTime time) {
        int hour = time.getHour();
        return (hour >= 8 && hour < 11) || (hour >= 17 && hour < 21);
    }

    public static boolean isNightHour(LocalDateTime time) {
        int hour = time.getHour();
        return hour >= 23 || hour < 5;
    }
}
