package com.ridehailing.model.ride;

import com.ridehailing.model.common.Money;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class FareReceipt {

    public static final int GST_PERCENT = 5;

    private final Money fareBeforeSurge;
    private final Money waitingCharge;
    private final Money surgeCharge;
    private final Money nightCharge;
    private final Money tripFare;
    private final Money couponDiscount;
    private final Money previousFeesTotal;
    private final List<OutstandingFee> previousFeeItems;
    private final Money subtotal;
    private final Money gst;
    private final Money total;

    public FareReceipt(Money fareBeforeSurge,
                       Money waitingCharge,
                       Money surgeCharge,
                       Money nightCharge,
                       Money couponDiscount,
                       List<OutstandingFee> previousFeeItems) {
        this.fareBeforeSurge = Objects.requireNonNull(fareBeforeSurge);
        this.waitingCharge = Objects.requireNonNull(waitingCharge);
        this.surgeCharge = Objects.requireNonNull(surgeCharge);
        this.nightCharge = Objects.requireNonNull(nightCharge);
        this.tripFare = fareBeforeSurge.plus(waitingCharge).plus(surgeCharge).plus(nightCharge);
        this.couponDiscount = Objects.requireNonNull(couponDiscount);
        this.previousFeeItems = previousFeeItems == null ? List.of() : List.copyOf(previousFeeItems);

        Money feeSum = Money.ZERO;
        for (OutstandingFee item : this.previousFeeItems) {
            feeSum = feeSum.plus(item.getAmount());
        }
        this.previousFeesTotal = feeSum;
        this.subtotal = tripFare.minus(couponDiscount).plus(previousFeesTotal);
        this.gst = subtotal.percent(GST_PERCENT);
        this.total = subtotal.plus(gst);
    }

    public Money getFareBeforeSurge() { return fareBeforeSurge; }
    public Money getWaitingCharge() { return waitingCharge; }
    public Money getSurgeCharge() { return surgeCharge; }
    public Money getNightCharge() { return nightCharge; }
    public Money getTripFare() { return tripFare; }
    public Money getCouponDiscount() { return couponDiscount; }
    public Money getPreviousFeesTotal() { return previousFeesTotal; }
    public List<OutstandingFee> getPreviousFeeItems() { return Collections.unmodifiableList(previousFeeItems); }
    public Money getSubtotal() { return subtotal; }
    public Money getGst() { return gst; }
    public Money getTotal() { return total; }

    public Money getNetRideAmountAfterCoupon() {
        return tripFare.minus(couponDiscount);
    }

    @Override
    public String toString() {
        return String.format(
                "Receipt[Base=%s, Wait=%s, Surge=%s, Night=%s, Trip=%s, Coupon=-%s, PrevFees=%s, Sub=%s, GST=%s, Total=%s]",
                fareBeforeSurge, waitingCharge, surgeCharge, nightCharge, tripFare,
                couponDiscount, previousFeesTotal, subtotal, gst, total
        );
    }
}
