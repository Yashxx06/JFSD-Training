package com.example.approvalflow.enums;

public enum RequestPriority {
    LOW(72),
    MEDIUM(48),
    HIGH(24),
    CRITICAL(8);

    private final int slaHours;

    RequestPriority(int slaHours) {
        this.slaHours = slaHours;
    }

    public int getSlaHours() {
        return slaHours;
    }
}
