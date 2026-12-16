package com.ridehailing.service;

import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.CashPayment;
import com.ridehailing.model.payment.Payable;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.payment.PaymentStatus;
import com.ridehailing.model.payment.UpiPayment;
import com.ridehailing.model.payment.WalletPayment;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;

import java.util.Random;

public final class PaymentService {

    public PaymentStatus process(Payable payable, Money amount) throws RideHailingException {
        return payable.pay(amount);
    }

    public Payable createPayment(PaymentMethod method, Customer customer, Captain captain,
                                 boolean upiOutage, Random random) {
        return switch (method) {
            case CASH -> new CashPayment(captain);
            case UPI -> new UpiPayment(customer.getUpiId(), upiOutage, random);
            case WALLET -> new WalletPayment(customer);
        };
    }
}
