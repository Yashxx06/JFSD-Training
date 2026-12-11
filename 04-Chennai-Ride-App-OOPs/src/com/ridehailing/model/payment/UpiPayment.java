package com.ridehailing.model.payment;

import com.ridehailing.model.common.Money;

import java.util.Objects;
import java.util.Random;

public final class UpiPayment implements Payable {

    private final String upiId;
    private final boolean bankOutage;
    private final Random random;
    private PaymentStatus status = PaymentStatus.NOT_ATTEMPTED;
    private String message = "Not attempted";

    public UpiPayment(String upiId, boolean bankOutage, Random random) {
        this.upiId = Objects.requireNonNull(upiId, "UPI ID cannot be null");
        this.bankOutage = bankOutage;
        this.random = Objects.requireNonNull(random, "Random cannot be null");
    }

    @Override
    public PaymentStatus pay(Money amount) {
        if (status != PaymentStatus.NOT_ATTEMPTED) {
            throw new IllegalStateException("Payment object can only be used once");
        }
        Objects.requireNonNull(amount, "Amount cannot be null");
        if (bankOutage) {
            this.status = PaymentStatus.FAILED;
            this.message = "UPI bank outage for " + upiId;
            return status;
        }
        long ref = 100_000_000_000L + (Math.abs(random.nextLong()) % 900_000_000_000L);
        this.status = PaymentStatus.SUCCESS;
        this.message = "UPI " + amount + " paid via " + upiId + " (Ref: " + ref + ")";
        return status;
    }

    @Override
    public PaymentMethod method() {
        return PaymentMethod.UPI;
    }

    @Override
    public PaymentStatus status() {
        return status;
    }

    @Override
    public String resultMessage() {
        return message;
    }
}
