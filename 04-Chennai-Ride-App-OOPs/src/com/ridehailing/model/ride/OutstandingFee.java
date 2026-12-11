package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;

import java.util.Objects;

public final class OutstandingFee {
    private final String sourceRideId;
    private final Captain owedToCaptain;
    private final Money amount;
    private final String reason;

    public OutstandingFee(String sourceRideId, Captain owedToCaptain, Money amount, String reason) {
        this.sourceRideId = Objects.requireNonNull(sourceRideId);
        this.owedToCaptain = Objects.requireNonNull(owedToCaptain);
        this.amount = Objects.requireNonNull(amount);
        this.reason = Objects.requireNonNull(reason);
    }

    public String getSourceRideId() { return sourceRideId; }
    public Captain getOwedToCaptain() { return owedToCaptain; }
    public Money getAmount() { return amount; }
    public String getReason() { return reason; }

    @Override
    public String toString() {
        return reason + " (" + amount + " for " + owedToCaptain.getId() + ")";
    }
}
