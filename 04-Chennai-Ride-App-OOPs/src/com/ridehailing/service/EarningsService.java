package com.ridehailing.service;

import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.user.Captain;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

public final class EarningsService {

    public static final int COMMISSION_PERCENT = 20;

    public static final class DayEarnings {
        private final String captainId;
        private final String captainName;
        private final LocalDate date;
        private int ridesCompleted;
        private Money captainEarnings = Money.ZERO;
        private Money cashCollected = Money.ZERO;
        private Money digitalCollected = Money.ZERO;

        public DayEarnings(String captainId, String captainName, LocalDate date) {
            this.captainId = captainId;
            this.captainName = captainName;
            this.date = date;
        }

        public String getCaptainId() { return captainId; }
        public String getCaptainName() { return captainName; }
        public LocalDate getDate() { return date; }
        public int getRidesCompleted() { return ridesCompleted; }
        public Money getCaptainEarnings() { return captainEarnings; }
        public Money getCashCollected() { return cashCollected; }
        public Money getDigitalCollected() { return digitalCollected; }

        void addRideEarnings(Money earned) {
            this.ridesCompleted++;
            this.captainEarnings = this.captainEarnings.plus(earned);
        }

        void addFeeEarnings(Money earned) {
            this.captainEarnings = this.captainEarnings.plus(earned);
        }

        void addCash(Money cash) {
            this.cashCollected = this.cashCollected.plus(cash);
        }

        void addDigital(Money digital) {
            this.digitalCollected = this.digitalCollected.plus(digital);
        }

        @Override
        public String toString() {
            return String.format("%s (%s) | Rides=%d | Earned=%s | Cash=%s | Digital=%s",
                    captainId, captainName, ridesCompleted, captainEarnings, cashCollected, digitalCollected);
        }
    }

    private final Map<String, DayEarnings> ledger = new LinkedHashMap<>();
    private Money totalPaidByCustomers = Money.ZERO;
    private Money totalCaptainEarnings = Money.ZERO;
    private Money totalCommission = Money.ZERO;
    private Money totalGst = Money.ZERO;
    private Money totalCashCollected = Money.ZERO;
    private Money totalDigitalCollected = Money.ZERO;

    public void recordPayment(Captain rideCaptain, LocalDate date, FareReceipt receipt, PaymentMethod method) {
        Money customerPaid = receipt.getTotal();
        Money rideNet = receipt.getNetRideAmountAfterCoupon();
        Money rideCommission = rideNet.percent(COMMISSION_PERCENT);
        Money rideCaptainShare = rideNet.minus(rideCommission);

        DayEarnings rideDay = getOrCreate(rideCaptain, date);
        rideDay.addRideEarnings(rideCaptainShare);

        totalPaidByCustomers = totalPaidByCustomers.plus(customerPaid);
        totalCaptainEarnings = totalCaptainEarnings.plus(rideCaptainShare);
        totalCommission = totalCommission.plus(rideCommission);
        totalGst = totalGst.plus(receipt.getGst());

        for (OutstandingFee fee : receipt.getPreviousFeeItems()) {
            Money feeAmount = fee.getAmount();
            Money feeCommission = feeAmount.percent(COMMISSION_PERCENT);
            Money owedCaptainShare = feeAmount.minus(feeCommission);
            getOrCreate(fee.getOwedToCaptain(), date).addFeeEarnings(owedCaptainShare);

            totalCaptainEarnings = totalCaptainEarnings.plus(owedCaptainShare);
            totalCommission = totalCommission.plus(feeCommission);
        }

        if (method == PaymentMethod.CASH) {
            rideDay.addCash(customerPaid);
            totalCashCollected = totalCashCollected.plus(customerPaid);
            Money duesToAdd = customerPaid.minus(rideCaptainShare);
            rideCaptain.addDues(duesToAdd);
        } else {
            rideDay.addDigital(customerPaid);
            totalDigitalCollected = totalDigitalCollected.plus(customerPaid);
        }
    }

    private DayEarnings getOrCreate(Captain captain, LocalDate date) {
        String key = captain.getId() + "|" + date;
        return ledger.computeIfAbsent(key, k -> new DayEarnings(captain.getId(), captain.getName(), date));
    }

    public Map<String, DayEarnings> getLedger() {
        return Map.copyOf(ledger);
    }

    public Money getTotalPaidByCustomers() { return totalPaidByCustomers; }
    public Money getTotalCaptainEarnings() { return totalCaptainEarnings; }
    public Money getTotalCommission() { return totalCommission; }
    public Money getTotalGst() { return totalGst; }
    public Money getTotalCashCollected() { return totalCashCollected; }
    public Money getTotalDigitalCollected() { return totalDigitalCollected; }

    public boolean isBalanced() {
        Money splitSum = totalCaptainEarnings.plus(totalCommission).plus(totalGst);
        Money modeSum = totalCashCollected.plus(totalDigitalCollected);
        return totalPaidByCustomers.equals(splitSum) && totalPaidByCustomers.equals(modeSum);
    }
}
