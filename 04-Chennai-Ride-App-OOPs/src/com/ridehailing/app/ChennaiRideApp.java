package com.ridehailing.app;

import com.ridehailing.exception.InvalidOtpException;
import com.ridehailing.exception.RideHailingException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.payment.PaymentMethod;
import com.ridehailing.model.ride.FareEstimate;
import com.ridehailing.model.ride.FareReceipt;
import com.ridehailing.model.ride.Ride;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.VehicleType;
import com.ridehailing.notification.NotificationLog;
import com.ridehailing.notification.PushNotifier;
import com.ridehailing.notification.SmsNotifier;
import com.ridehailing.notification.WhatsAppNotifier;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;
import com.ridehailing.service.EarningsService;
import com.ridehailing.service.FareService;
import com.ridehailing.service.MatchingService;
import com.ridehailing.service.PaymentService;
import com.ridehailing.service.RatingService;
import com.ridehailing.service.RideService;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

public final class ChennaiRideApp {

    private ChennaiRideApp() {
    }

    public static void main(String[] args) {
        SimulatedClock clock = new SimulatedClock(LocalDateTime.of(2026, 12, 11, 8, 30));
        Random random = new Random(42L);

        CustomerService customerService = new CustomerService();
        CaptainService captainService = new CaptainService();
        FareService fareService = new FareService();
        MatchingService matchingService = new MatchingService(captainService);
        PaymentService paymentService = new PaymentService();
        EarningsService earningsService = new EarningsService();
        RatingService ratingService = new RatingService(captainService);
        NotificationLog notificationLog = new NotificationLog();

        RideService rideService = new RideService(
                clock,
                random,
                fareService,
                matchingService,
                paymentService,
                earningsService,
                List.of(
                        new PushNotifier(notificationLog),
                        new SmsNotifier(notificationLog),
                        new WhatsAppNotifier(notificationLog)
                )
        );

        try {
            ChennaiWorld.seedCustomers(customerService);
            ChennaiWorld.seedCaptains(captainService, clock.now());

            Customer arun = customerService.getAll().get(0);
            Customer divya = customerService.getAll().get(1);
            Customer karthik = customerService.getAll().get(2);
            Customer meera = customerService.getAll().get(3);

            System.out.println("=== CHENNAI RIDE APP — SIMULATED WORKING DAY ===");

            // 1. Fare estimates at 9:10 AM (Egmore -> Tambaram)
            clock.setTime(LocalDateTime.of(2026, 12, 11, 9, 10));
            System.out.println("\n1. Fare Estimates (Egmore -> Tambaram at 09:10):");
            for (FareEstimate est : rideService.getEstimates(ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM)) {
                System.out.println("  " + est);
            }

            // 2 & 3. Cab Economy Egmore -> Tambaram (nearest Prakash rejects > 10km, Ramesh accepts) + Wallet pay
            System.out.println("\n2 & 3. Happy Path + Rejection (Cab Economy Egmore -> Tambaram, Wallet):");
            Ride r1 = rideService.bookRide(arun, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.CAB_ECONOMY, 2, PaymentMethod.WALLET);
            for (String entry : rideService.dispatch(r1)) {
                System.out.println("  " + entry);
            }
            clock.advanceMinutes(12);
            rideService.captainArrives(r1);
            clock.advanceMinutes(2);
            rideService.startRide(r1, r1.revealOtpTo(arun));
            clock.advanceMinutes(45);
            FareReceipt rec1 = rideService.finishAndPay(r1);
            System.out.println("  " + rec1);
            System.out.println("  Timeline:\n" + r1.timelineAsText());

            // 4. Late cancellation (customer cancels 4 minutes after assignment)
            System.out.println("4. Late Cancellation:");
            Ride r2 = rideService.bookRide(divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.GUINDY,
                    VehicleType.AUTO, 1, PaymentMethod.UPI);
            rideService.dispatch(r2);
            clock.advanceMinutes(4);
            Money lateFee = rideService.cancelByCustomer(r2);
            System.out.println("  Cancelled " + r2.getId() + ", late fee added to next ride: " + lateFee);

            // 5. No-show (captain arrives, waits 5 minutes, marks no-show)
            System.out.println("\n5. Customer No-Show:");
            divya.updateLocation(ChennaiPlaces.GUINDY);
            Ride r3 = rideService.bookRide(divya, ChennaiPlaces.GUINDY, ChennaiPlaces.VELACHERY,
                    VehicleType.AUTO, 1, PaymentMethod.UPI);
            rideService.dispatch(r3);
            clock.advanceMinutes(5);
            rideService.captainArrives(r3);
            clock.advanceMinutes(6);
            Money noShowFee = rideService.markCustomerNoShow(r3);
            System.out.println("  No-show on " + r3.getId() + ", fee carried forward: " + noShowFee);

            // 6. Wrong OTP twice then right OTP; then 3 wrong OTPs -> auto-cancel
            System.out.println("\n6. OTP Verification Flows:");
            meera.updateLocation(ChennaiPlaces.T_NAGAR);
            Ride r4 = rideService.bookRide(meera, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.CASH);
            rideService.dispatch(r4);
            clock.advanceMinutes(25);
            rideService.captainArrives(r4);
            try { rideService.startRide(r4, "0000"); } catch (InvalidOtpException ex) {
                System.out.println("  Attempt 1: " + ex.getMessage() + " (left=" + ex.getAttemptsLeft() + ")");
            }
            try { rideService.startRide(r4, "9999"); } catch (InvalidOtpException ex) {
                System.out.println("  Attempt 2: " + ex.getMessage() + " (left=" + ex.getAttemptsLeft() + ")");
            }
            rideService.startRide(r4, r4.revealOtpTo(meera));
            clock.advanceMinutes(30);
            rideService.finishAndPay(r4);
            System.out.println("  Ride " + r4.getId() + " completed after valid OTP.");

            Ride r5 = rideService.bookRide(karthik, ChennaiPlaces.GUINDY, ChennaiPlaces.CHENNAI_AIRPORT,
                    VehicleType.AUTO, 1, PaymentMethod.CASH);
            rideService.dispatch(r5);
            clock.advanceMinutes(20);
            rideService.captainArrives(r5);
            for (int attempt = 1; attempt <= 3; attempt++) {
                try {
                    rideService.startRide(r5, "1111");
                } catch (InvalidOtpException ex) {
                    System.out.println("  " + r5.getId() + " wrong OTP #" + attempt + " -> status=" + r5.getStatus());
                }
            }

            // 7. Change destination mid-trip & end early on another ride
            System.out.println("\n7. Change Destination & End Early:");
            arun.updateLocation(ChennaiPlaces.TAMBARAM);
            Ride r6 = rideService.bookRide(arun, ChennaiPlaces.TAMBARAM, ChennaiPlaces.CHROMEPET,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.WALLET);
            rideService.dispatch(r6);
            clock.advanceMinutes(30);
            rideService.captainArrives(r6);
            rideService.startRide(r6, r6.revealOtpTo(arun));
            clock.advanceMinutes(5);
            rideService.changeDestination(r6, ChennaiPlaces.GUINDY);
            clock.advanceMinutes(40);
            FareReceipt rec6 = rideService.finishAndPay(r6);
            System.out.println("  Changed destination " + r6.getId() + " -> " + rec6.getTotal());

            meera.updateLocation(ChennaiPlaces.EGMORE);
            Ride r7 = rideService.bookRide(meera, ChennaiPlaces.EGMORE, ChennaiPlaces.TAMBARAM,
                    VehicleType.BIKE, 1, PaymentMethod.UPI);
            rideService.dispatch(r7);
            clock.advanceMinutes(15);
            rideService.captainArrives(r7);
            rideService.startRide(r7, r7.revealOtpTo(meera));
            clock.advanceMinutes(10);
            rideService.endEarly(r7);
            FareReceipt rec7 = rideService.finishAndPay(r7);
            System.out.println("  Ended early " + r7.getId() + " at " + r7.getCurrentDrop().getName() + " -> " + rec7.getTotal());

            // 8. UPI outage -> PAYMENT_PENDING -> booking refused -> retry Cash succeeds
            System.out.println("\n8. UPI Failure -> PAYMENT_PENDING -> Retry with Cash:");
            divya.updateLocation(ChennaiPlaces.EGMORE);
            Ride r8 = rideService.bookRide(divya, ChennaiPlaces.EGMORE, ChennaiPlaces.T_NAGAR,
                    VehicleType.CAB_ECONOMY, 1, PaymentMethod.UPI);
            rideService.dispatch(r8);
            clock.advanceMinutes(25);
            rideService.captainArrives(r8);
            rideService.startRide(r8, r8.revealOtpTo(divya));
            clock.advanceMinutes(35);
            rideService.setBankUpiOutage(true);
            rideService.finishAndPay(r8);
            System.out.println("  After outage, status=" + r8.getStatus());
            try {
                rideService.bookRide(divya, ChennaiPlaces.T_NAGAR, ChennaiPlaces.EGMORE, VehicleType.BIKE, 1);
            } catch (RideHailingException ex) {
                System.out.println("  Blocked new booking: " + ex.getMessage());
            }
            rideService.setBankUpiOutage(false);
            FareReceipt rec8 = rideService.retryPayment(r8, PaymentMethod.CASH);
            System.out.println("  Retry with Cash succeeded: " + rec8.getTotal() + " (included carried-forward fees: " + rec8.getPreviousFeesTotal() + ")");

            // 9. Cash dues > 500 check (Selvam owes 540)
            System.out.println("\n9. High Cash Dues Eligibility Check:");
            Captain selvam = captainService.getAll().stream()
                    .filter(c -> c.getName().startsWith("Selvam"))
                    .findFirst().orElseThrow();
            System.out.println("  Selvam blocked for cash? " + selvam.isBlockedForCash() + " (dues=" + selvam.getDuesOwed() + ")");

            // 10. Night ride at 11:30 PM with FIRSTRIDE coupon
            System.out.println("\n10. Night Ride (23:30) with FIRSTRIDE Coupon:");
            clock.setTime(LocalDateTime.of(2026, 12, 11, 23, 30));
            arun.updateLocation(ChennaiPlaces.GUINDY);
            Ride r9 = rideService.bookRide(arun, ChennaiPlaces.GUINDY, ChennaiPlaces.KOYAMBEDU,
                    VehicleType.CAB_PREMIUM, 3, PaymentMethod.UPI, "FIRSTRIDE");
            rideService.dispatch(r9);
            clock.advanceMinutes(25);
            rideService.captainArrives(r9);
            rideService.startRide(r9, r9.revealOtpTo(arun));
            clock.advanceMinutes(35);
            FareReceipt rec9 = rideService.finishAndPay(r9);
            System.out.println("  " + rec9);

            // 11. Ratings & Leaderboard
            System.out.println("\n11. Ratings & Leaderboard:");
            ratingService.rateCaptain(r1, 5);
            ratingService.rateCustomer(r1, 5);
            ratingService.rateCaptain(r4, 5);
            ratingService.rateCaptain(r8, 4);
            ratingService.rateCaptain(r9, 5);
            for (Captain cap : ratingService.leaderboard()) {
                System.out.printf("  %s (%s) — avg %.2f (%d ratings)%n",
                        cap.getName(), cap.getId(), cap.getAverageRating(), cap.getRatingCount());
            }
            System.out.println("  Flagged captains (<4.0 with >=5 ratings): " + ratingService.flaggedCaptains());

            // 12. End-of-day earnings report
            System.out.println("\n12. End-of-Day Earnings Report:");
            earningsService.getLedger().values().forEach(de -> System.out.println("  " + de));
            System.out.println("  Total Paid by Customers : " + earningsService.getTotalPaidByCustomers());
            System.out.println("  Total Captain Earnings  : " + earningsService.getTotalCaptainEarnings());
            System.out.println("  Total Platform Comm.    : " + earningsService.getTotalCommission());
            System.out.println("  Total GST               : " + earningsService.getTotalGst());
            System.out.println("  Books balanced          : " + (earningsService.isBalanced() ? "YES" : "NO"));
            System.out.println("  Notifications sent      : " + notificationLog.getAll().size());

        } catch (RideHailingException | RuntimeException ex) {
            System.out.println("Handled error: " + ex.getMessage());
        }
    }
}
