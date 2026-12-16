package com.ridehailing.check;

import com.ridehailing.exception.*;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Location;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.OutstandingFee;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.ride.RideRequest;
import com.ridehailing.model.ride.RideStatus;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.RideEvent;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.service.*;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

public final class SelfCheck {

    private int passed = 0;
    private int failed = 0;

    private void check(String name, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + name);
        } else {
            failed++;
            System.out.println("[FAIL] " + name);
        }
    }

    public static void main(String[] args) throws Exception {
        new SelfCheck().runAll();
    }

    private void runAll() throws Exception {
        FareService fareService = new FareService();

        // 1. Money rounding
        check("1. Money.of(\"10.005\") == ₹10.01", Money.of("10.005").equals(Money.of("10.01")));

        // 2. Negative money throws
        boolean negThrew = false;
        try {
            Money.of(10).minus(Money.of(20));
        } catch (IllegalArgumentException ex) {
            negThrew = true;
        }
        check("2. Negative Money throws IllegalArgumentException", negThrew);

        // 3. Invalid TN plate throws
        boolean badPlate = false;
        try {
            new Bike("KA-01-AB-1234", "Splendor");
        } catch (IllegalArgumentException ex) {
            badPlate = true;
        }
        check("3. Non-TN plate throws IllegalArgumentException", badPlate);

        // 4. Bike minimum fare
        Bike bike = new Bike("TN-09-AB-1234", "Splendor");
        check("4. Bike 1 km, 3 min == minimum ₹25.00",
                bike.calculateBaseFare(1.0, 3).equals(Money.of(25)));

        // 5. Worked Example 1
        CabEconomy cabEcon = new CabEconomy("TN-01-AB-2000", "Dzire");
        FareReceipt ex1 = fareService.buildReceipt(cabEcon, 10.0, 25, 0, 1.0, false, null, List.of());
        check("5. Worked Example 1 == ₹238.88", ex1.getTotal().equals(Money.of("238.88")));

        // 6. Worked Example 2
        Auto auto = new Auto("TN-01-AB-3000", "Bajaj");
        Captain dummyCap = new Captain("Fee Cap", "+91 98401 99999", ChennaiPlaces.GUINDY, auto);
        OutstandingFee prevFee = new OutstandingFee("RIDE-0", dummyCap, Money.of(25), "No-show");
        FareReceipt ex2 = fareService.buildReceipt(auto, 8.0, 20, 6, 1.2, true, "FIRSTRIDE", List.of(prevFee));
        check("6. Worked Example 2 == ₹178.00", ex2.getTotal().equals(Money.of("178.00")));

        // 7 & 8. Surge calculations
        double s7 = fareService.calculateSurge(LocalDateTime.of(2026, 12, 11, 9, 0), ChennaiPlaces.CHENNAI_CENTRAL, 4, 2);
        check("7. Surge peak+hotspot 4 open, 2 free == 1.8", Double.compare(s7, 1.8) == 0);

        double s8 = fareService.calculateSurge(LocalDateTime.of(2026, 12, 11, 15, 0), ChennaiPlaces.EGMORE, 0, 0);
        check("8. Surge off-peak 0 free == 1.5", Double.compare(s8, 1.5) == 0);

        // Set up services for behavioral checks
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 11, 9, 0));
        CustomerService customerSvc = new CustomerService();
        CaptainService captainSvc = new CaptainService();
        MatchingService matchingSvc = new MatchingService(captainSvc);
        PaymentService paymentSvc = new PaymentService();
        EarningsService earningsSvc = new EarningsService();
        RatingService ratingSvc = new RatingService(captainSvc);
        NotificationLog notifLog = new NotificationLog();
        RideService rideSvc = new RideService(clock, new Random(7L), fareService, matchingSvc, paymentSvc, earningsSvc,
                List.of(new PushNotifier(notifLog), new SmsNotifier(notifLog)));

        Customer c1 = customerSvc.register(new Customer("Test One", "+91 98401 00001", ChennaiPlaces.EGMORE, "t1@okaxis", Money.of(500)));
        Customer c2 = customerSvc.register(new Customer("Test Two", "+91 98401 00002", ChennaiPlaces.EGMORE, "t2@okaxis", Money.of(50)));
        Captain cap1 = new Captain("Cap One", "+91 98402 00001", ChennaiPlaces.EGMORE, new CabEconomy("TN-09-CD-1111", "Dzire"), 60.0, 0, 0, Money.ZERO, true);
        cap1.goOnline(ChennaiPlaces.EGMORE, clock.now());
        captainSvc.register(cap1);

        Captain cap2 = new Captain("Cap Two", "+91 98402 00002", ChennaiPlaces.EGMORE, new CabEconomy("TN-09-CD-1112", "Aura"), 60.0, 0, 0, Money.ZERO, true);
        cap2.goOnline(ChennaiPlaces.EGMORE, clock.now());
        captainSvc.register(cap2);

        Captain cap3 = new Captain("Cap Three", "+91 98402 00003", ChennaiPlaces.EGMORE, new CabEconomy("TN-09-CD-1113", "Xcent"), 60.0, 0, 0, Money.ZERO, true);
        cap3.goOnline(ChennaiPlaces.EGMORE, clock.now());
        captainSvc.register(cap3);

        // 9. Active ride blocks second booking
        Ride r1 = rideSvc.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        boolean activeBlocked = false;
        try {
            rideSvc.bookRide(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        } catch (ActiveRideExistsException ex) {
            activeBlocked = true;
        }
        check("9. Booking with active ride throws ActiveRideExistsException", activeBlocked);

        // 10. 4 passengers on Auto rejected
        boolean capExceeded = false;
        try {
            rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.AUTO, 4);
        } catch (InvalidBookingException ex) {
            capExceeded = true;
        }
        check("10. 4 passengers on Auto throws InvalidBookingException", capExceeded);

        // 11. start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException
        rideSvc.dispatch(r1);
        boolean badStart = false;
        try {
            r1.start(r1.revealOtpTo(c1), clock.now(), 10);
        } catch (InvalidRideStatusException ex) {
            badStart = true;
        }
        check("11. start() while CAPTAIN_ASSIGNED throws InvalidRideStatusException", badStart);

        // 12. Cancelling IN_PROGRESS throws InvalidRideStatusException
        clock.advanceMinutes(5);
        rideSvc.captainArrives(r1);
        rideSvc.startRide(r1, r1.revealOtpTo(c1));
        boolean badCancel = false;
        try {
            rideSvc.cancelByCustomer(r1);
        } catch (InvalidRideStatusException ex) {
            badCancel = true;
        }
        check("12. Cancelling IN_PROGRESS throws InvalidRideStatusException", badCancel);

        // 14. Changing destination twice throws
        clock.advanceMinutes(5);
        rideSvc.changeDestination(r1, ChennaiPlaces.VELACHERY);
        boolean secondChange = false;
        try {
            rideSvc.changeDestination(r1, ChennaiPlaces.TAMBARAM);
        } catch (InvalidRideStatusException ex) {
            secondChange = true;
        }
        check("14. Changing destination twice throws", secondChange);

        clock.advanceMinutes(30);
        rideSvc.finishAndPay(r1);

        // 13. 3 wrong OTPs -> CANCELLED with OTP_FAILED, fee 0
        Ride rOtp = rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        rideSvc.dispatch(rOtp);
        clock.advanceMinutes(5);
        rideSvc.captainArrives(rOtp);
        for (int i = 0; i < 3; i++) {
            try { rideSvc.startRide(rOtp, "9999"); } catch (InvalidOtpException ignored) {}
        }
        check("13. Third wrong OTP cancels with OTP_FAILED and ₹0 fee",
                rOtp.getStatus() == RideStatus.CANCELLED && rOtp.getCancellationFee().equals(Money.ZERO));

        // 15. Customer cancels within 2 min -> ₹0 fee
        Ride rFreeCancel = rideSvc.bookRide(c2, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY, VehicleType.CAB_ECONOMY, 1);
        rideSvc.dispatch(rFreeCancel);
        clock.advanceMinutes(1);
        Money cancelFee = rideSvc.cancelByCustomer(rFreeCancel);
        check("15. Customer cancels within 2 min -> ₹0 fee", cancelFee.equals(Money.ZERO));

        // 16. Wallet ₹50 < ₹238.88 throws InsufficientWalletBalanceException, balance stays ₹50
        boolean walletFailed = false;
        try {
            c2.debitWallet(Money.of("238.88"));
        } catch (InsufficientWalletBalanceException ex) {
            walletFailed = true;
        }
        check("16. Low wallet throws and preserves balance ₹50",
                walletFailed && c2.getWalletBalance().equals(Money.of(50)));

        // 17. Paying COMPLETED ride again throws InvalidRideStatusException
        boolean doublePay = false;
        try {
            r1.complete(PaymentMethod.CASH, clock.now());
        } catch (InvalidRideStatusException ex) {
            doublePay = true;
        }
        check("17. Paying COMPLETED ride again throws InvalidRideStatusException", doublePay);

        // 18. Captain with ₹540 dues not eligible for cash
        Captain duesCap = new Captain("Dues Cap", "+91 98402 99999", ChennaiPlaces.EGMORE,
                new Auto("TN-09-ZZ-9999", "Bajaj"), 50.0, 0, 0, Money.of(540), true);
        duesCap.goOnline(ChennaiPlaces.EGMORE, clock.now());
        RideRequest cashReq = new RideRequest(c1, ChennaiPlaces.EGMORE, ChennaiPlaces.GUINDY,
                VehicleType.AUTO, 1, PaymentMethod.CASH, null, clock.now());
        check("18. Captain with ₹540 dues not eligible for cash",
                matchingSvc.ineligibilityReason(duesCap, cashReq, clock.now(), "RIDE-X") != null);

        // 19. Captain on a ride calling goOffline() throws CaptainBusyException
        cap1.acceptRide("RIDE-TEST", clock.now());
        boolean busyOffline = false;
        try {
            cap1.goOffline();
        } catch (CaptainBusyException ex) {
            busyOffline = true;
        }
        cap1.releaseCancelledOffer(clock.now());
        check("19. Captain ON_RIDE calling goOffline() throws CaptainBusyException", busyOffline);

        // 20. Rating a cancelled ride throws InvalidRideStatusException
        boolean rateCancelled = false;
        try {
            ratingSvc.rateCaptain(rFreeCancel, 5);
        } catch (InvalidRideStatusException ex) {
            rateCancelled = true;
        }
        check("20. Rating cancelled ride throws InvalidRideStatusException", rateCancelled);

        // 21. SmsNotifier.handles(RIDE_STARTED) is false
        check("21. SmsNotifier.handles(RIDE_STARTED) == false",
                !new SmsNotifier(notifLog).handles(RideEvent.RIDE_STARTED));

        // 22. Another customer asking for OTP throws IllegalArgumentException
        boolean wrongOtpViewer = false;
        try {
            r1.revealOtpTo(c2);
        } catch (IllegalArgumentException ex) {
            wrongOtpViewer = true;
        }
        check("22. Another customer asking for OTP throws IllegalArgumentException", wrongOtpViewer);

        // 23. getRideHistory().add(...) throws UnsupportedOperationException
        boolean unmodifiableHist = false;
        try {
            c1.getRideHistory().add(r1);
        } catch (UnsupportedOperationException ex) {
            unmodifiableHist = true;
        }
        check("23. getRideHistory() is unmodifiable", unmodifiableHist);

        // 24. Two Money.of(20) objects equal
        check("24. Money.of(20).equals(Money.of(\"20.00\"))",
                Money.of(20).equals(Money.of("20.00")));

        // 25. EarningsService balanced + Worked Example 3 cash split
        EarningsService splitCheck = new EarningsService();
        Auto splitAuto = new Auto("TN-01-XY-5555", "Bajaj");
        Captain rideCap = new Captain("Ride Cap", "+91 98402 88881", ChennaiPlaces.EGMORE, splitAuto);
        Captain feeCap = new Captain("NoShow Cap", "+91 98402 88882", ChennaiPlaces.EGMORE, splitAuto);
        FareReceipt ex3 = fareService.buildReceipt(splitAuto, 8.0, 20, 6, 1.2, true, "FIRSTRIDE",
                List.of(new OutstandingFee("R-OLD", feeCap, Money.of(25), "No-show")));
        splitCheck.recordPayment(rideCap, clock.today(), ex3, PaymentMethod.CASH);
        check("25. Worked Example 3 cash dues == ₹62.38 and books balanced",
                rideCap.getDuesOwed().equals(Money.of("62.38")) && splitCheck.isBalanced());

        // 26. Worked Example 3 commission & earnings totals
        check("26. Worked Example 3 commission == ₹33.90 and GST == ₹8.48",
                splitCheck.getTotalCommission().equals(Money.of("33.90"))
                        && splitCheck.getTotalGst().equals(Money.of("8.48")));

        // 27. Location equality by coordinates only
        Location locA = new Location("Spot A", 13.0732, 80.2609);
        Location locB = new Location("Spot B", 13.0732, 80.2609);
        check("27. Location equals by coordinates regardless of name", locA.equals(locB));

        System.out.println("\nSelfCheck summary: " + passed + " passed, " + failed + " failed.");
        if (failed > 0) {
            System.exit(1);
        }
    }
}
