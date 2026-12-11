package com.ridehailing.app;

import com.ridehailing.exception.CaptainNotEligibleException;
import com.ridehailing.model.common.ChennaiPlaces;
import com.ridehailing.model.common.Money;
import com.ridehailing.model.user.Captain;
import com.ridehailing.model.user.Customer;
import com.ridehailing.model.vehicle.Auto;
import com.ridehailing.model.vehicle.Bike;
import com.ridehailing.model.vehicle.CabEconomy;
import com.ridehailing.model.vehicle.CabPremium;
import com.ridehailing.service.CaptainService;
import com.ridehailing.service.CustomerService;

import java.time.LocalDateTime;

public final class ChennaiWorld {

    private ChennaiWorld() {
    }

    public static void seedCustomers(CustomerService customerService) {
        customerService.register(new Customer("Arun Kumar", "+91 98401 11111", ChennaiPlaces.EGMORE, "arun@okhdfcbank", Money.of(1500)));
        customerService.register(new Customer("Divya Menon", "+91 98401 22222", ChennaiPlaces.T_NAGAR, "divya@okicici", Money.of(600)));
        customerService.register(new Customer("Karthik Raj", "+91 98401 33333", ChennaiPlaces.GUINDY, "karthik@oksbi", Money.of(50)));
        customerService.register(new Customer("Meera Krishnan", "+91 98401 44444", ChennaiPlaces.VELACHERY, "meera@okaxis", Money.of(900)));
    }

    public static void seedCaptains(CaptainService captainService, LocalDateTime onlineTime)
            throws CaptainNotEligibleException {
        // 2 Bikes
        Captain b1 = new Captain("Surya Prakash", "+91 98402 10001", ChennaiPlaces.EGMORE,
                new Bike("TN-09-AB-1001", "Honda Shine", "Black"));
        b1.verifyKyc();
        b1.goOnline(ChennaiPlaces.EGMORE, onlineTime);

        Captain b2 = new Captain("Vignesh S", "+91 98402 10002", ChennaiPlaces.T_NAGAR,
                new Bike("TN-09-AB-1002", "TVS Apache"));
        // Left in KYC_PENDING intentionally to test KYC gate

        // 2 Autos (one with high dues > 500)
        Captain a1 = new Captain("Murugan R", "+91 98402 20001", ChennaiPlaces.GUINDY,
                new Auto("TN-01-CD-2001", "Bajaj RE"), 25.0, 6, 28, Money.ZERO, true);
        a1.goOnline(ChennaiPlaces.GUINDY, onlineTime);

        Captain a2 = new Captain("Selvam K", "+91 98402 20002", ChennaiPlaces.VELACHERY,
                new Auto("TN-01-CD-2002", "Piaggio Ape"), 30.0, 5, 18, Money.of(540), true);
        a2.goOnline(ChennaiPlaces.VELACHERY, onlineTime); // Flagged (avg 3.6) + blocked for cash

        // 2 Cab Economy (one short-trip preference)
        Captain ce1 = new Captain("Prakash N", "+91 98402 30001", ChennaiPlaces.CHENNAI_CENTRAL,
                new CabEconomy("TN-02-EF-3001", "Maruti Dzire"), 10.0, 4, 19, Money.ZERO, true);
        ce1.goOnline(ChennaiPlaces.CHENNAI_CENTRAL, onlineTime);

        Captain ce2 = new Captain("Ramesh B", "+91 98402 30002", ChennaiPlaces.T_NAGAR,
                new CabEconomy("TN-02-EF-3002", "Hyundai Aura", "Silver"), 40.0, 5, 24, Money.ZERO, true);
        ce2.goOnline(ChennaiPlaces.T_NAGAR, onlineTime);

        // 2 Cab Premium
        Captain cp1 = new Captain("Anand V", "+91 98402 40001", ChennaiPlaces.KOYAMBEDU,
                new CabPremium("TN-07-GH-4001", "Toyota Innova", "White"), 50.0, 5, 25, Money.ZERO, true);
        cp1.goOnline(ChennaiPlaces.KOYAMBEDU, onlineTime);

        Captain cp2 = new Captain("Deepak M", "+91 98402 40002", ChennaiPlaces.CHENNAI_AIRPORT,
                new CabPremium("TN-07-GH-4002", "Kia Carens", "Grey"), 60.0, 5, 22, Money.ZERO, true);
        cp2.goOnline(ChennaiPlaces.CHENNAI_AIRPORT, onlineTime);

        captainService.register(b1);
        captainService.register(b2);
        captainService.register(a1);
        captainService.register(a2);
        captainService.register(ce1);
        captainService.register(ce2);
        captainService.register(cp1);
        captainService.register(cp2);
    }
}
