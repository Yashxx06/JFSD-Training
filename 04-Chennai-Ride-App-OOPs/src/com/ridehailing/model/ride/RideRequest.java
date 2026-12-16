package com.ridehailing.model.ride;

import com.ridehailing.model.common.Location;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;

import java.time.LocalDateTime;
import java.util.Objects;

public final class RideRequest {
    private final Customer customer;
    private final Location pickup;
    private final Location drop;
    private final VehicleType vehicleType;
    private final int passengers;
    private final PaymentMethod paymentMethod;
    private final String couponCode;
    private final LocalDateTime requestedAt;

    public RideRequest(Customer customer, Location pickup, Location drop,
                       VehicleType vehicleType, int passengers,
                       PaymentMethod paymentMethod, String couponCode,
                       LocalDateTime requestedAt) {
        this.customer = Objects.requireNonNull(customer);
        this.pickup = Objects.requireNonNull(pickup);
        this.drop = Objects.requireNonNull(drop);
        this.vehicleType = Objects.requireNonNull(vehicleType);
        this.passengers = passengers;
        this.paymentMethod = Objects.requireNonNull(paymentMethod);
        this.couponCode = couponCode;
        this.requestedAt = Objects.requireNonNull(requestedAt);
    }

    public Customer getCustomer() { return customer; }
    public Location getPickup() { return pickup; }
    public Location getDrop() { return drop; }
    public VehicleType getVehicleType() { return vehicleType; }
    public int getPassengers() { return passengers; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public String getCouponCode() { return couponCode; }
    public LocalDateTime getRequestedAt() { return requestedAt; }
}
