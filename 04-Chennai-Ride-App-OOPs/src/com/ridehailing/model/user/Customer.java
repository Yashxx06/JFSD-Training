package com.ridehailing.model.user;

import com.ridehailing.exception.InsufficientWalletBalanceException;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class Customer extends User {

    private static int nextCustomerSeq = 1001;
    private static final Money MAX_TOP_UP = Money.of(10000);

    private final String upiId;
    private Money walletBalance;
    private final List<Ride> rideHistory = new ArrayList<>();
    private final List<OutstandingFee> outstandingFees = new ArrayList<>();
    private final Set<String> usedCoupons = new HashSet<>();

    public Customer(String name, String phone, Location location, String upiId) {
        this(name, phone, location, upiId, Money.ZERO);
    }

    public Customer(String name, String phone, Location location, String upiId, Money openingBalance) {
        super("CUS-" + (nextCustomerSeq++), name, phone, location);
        if (upiId == null || !upiId.contains("@") || upiId.isBlank()) {
            throw new IllegalArgumentException("Invalid UPI ID (must contain @): " + upiId);
        }
        this.upiId = upiId.trim();
        this.walletBalance = Objects.requireNonNull(openingBalance, "Opening wallet balance cannot be null");
    }

    @Override
    public String getRole() {
        return "CUSTOMER";
    }

    public String getUpiId() {
        return upiId;
    }

    public Money getWalletBalance() {
        return walletBalance;
    }

    public void topUpWallet(Money amount) {
        Objects.requireNonNull(amount, "Top-up amount cannot be null");
        if (!amount.isGreaterThan(Money.ZERO) || amount.isGreaterThan(MAX_TOP_UP)) {
            throw new IllegalArgumentException("Top-up must be > ₹0.00 and <= ₹10,000.00");
        }
        this.walletBalance = this.walletBalance.plus(amount);
    }

    public void debitWallet(Money amount) throws InsufficientWalletBalanceException {
        Objects.requireNonNull(amount, "Debit amount cannot be null");
        if (walletBalance.isLessThan(amount)) {
            throw new InsufficientWalletBalanceException(walletBalance, amount);
        }
        this.walletBalance = this.walletBalance.minus(amount);
    }

    public void updateLocation(Location location) {
        moveTo(location);
    }

    public void recordRide(Ride ride) {
        rideHistory.add(Objects.requireNonNull(ride, "Ride cannot be null"));
    }

    public List<Ride> getRideHistory() {
        return Collections.unmodifiableList(rideHistory);
    }

    public void addOutstandingFee(OutstandingFee fee) {
        outstandingFees.add(Objects.requireNonNull(fee, "Fee cannot be null"));
    }

    public List<OutstandingFee> getOutstandingFees() {
        return Collections.unmodifiableList(outstandingFees);
    }

    public List<OutstandingFee> consumeOutstandingFees() {
        List<OutstandingFee> copy = List.copyOf(outstandingFees);
        outstandingFees.clear();
        return copy;
    }

    public boolean hasUsedCoupon(String couponCode) {
        return couponCode != null && usedCoupons.contains(couponCode.trim().toUpperCase(Locale.ROOT));
    }

    public void markCouponUsed(String couponCode) {
        if (couponCode != null && !couponCode.isBlank()) {
            usedCoupons.add(couponCode.trim().toUpperCase(Locale.ROOT));
        }
    }
}
