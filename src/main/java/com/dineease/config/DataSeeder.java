package com.dineease.config;

import com.dineease.model.Customer;
import com.dineease.model.DiningTable;
import com.dineease.model.Reservation;
import com.dineease.repository.CustomerRepository;
import com.dineease.repository.DiningTableRepository;
import com.dineease.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;

/** Inserts demo data the first time the app runs on an empty database. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final DiningTableRepository tables;
    private final CustomerRepository customers;
    private final ReservationRepository reservations;
    private final boolean enabled;

    public DataSeeder(DiningTableRepository tables, CustomerRepository customers,
                      ReservationRepository reservations,
                      @Value("${dineease.seed-demo-data:true}") boolean enabled) {
        this.tables = tables;
        this.customers = customers;
        this.reservations = reservations;
        this.enabled = enabled;
    }

    @Override
    public void run(String... args) {
        if (!enabled || tables.count() > 0 || customers.count() > 0) return;

        DiningTable t1 = tables.save(new DiningTable("T1", 2, "Indoor"));
        DiningTable t2 = tables.save(new DiningTable("T2", 4, "Indoor"));
        DiningTable t3 = tables.save(new DiningTable("T3", 4, "Outdoor"));
        DiningTable t4 = tables.save(new DiningTable("T4", 6, "Rooftop"));
        DiningTable t5 = tables.save(new DiningTable("T5", 10, "Private Room"));
        DiningTable t6 = new DiningTable("T6", 2, "Outdoor");
        t6.setStatus(DiningTable.Status.OUT_OF_SERVICE);
        tables.save(t6);

        Customer c1 = customer("Arun Kumar", "arun@example.com", "9876543210", "Prefers window seat");
        Customer c2 = customer("Priya Sharma", "priya@example.com", "9123456780", "Vegetarian");
        Customer c3 = customer("Karthik R", "karthik@example.com", "9988776655", null);

        LocalDate today = LocalDate.now();
        reservation(c1, t2, today, LocalTime.of(19, 0), 90, 4, Reservation.Status.CONFIRMED, "Birthday - need a cake");
        reservation(c2, t4, today, LocalTime.of(20, 30), 120, 6, Reservation.Status.PENDING, null);
        reservation(c3, t1, today.plusDays(1), LocalTime.of(13, 0), 60, 2, Reservation.Status.CONFIRMED, "Quiet corner");
        reservation(c1, t5, today.plusDays(3), LocalTime.of(19, 30), 150, 8, Reservation.Status.PENDING, "Family dinner");
    }

    private Customer customer(String name, String email, String phone, String notes) {
        Customer c = new Customer();
        c.setName(name);
        c.setEmail(email);
        c.setPhone(phone);
        c.setNotes(notes);
        return customers.save(c);
    }

    private void reservation(Customer c, DiningTable t, LocalDate d, LocalTime time, int dur, int guests,
                             Reservation.Status s, String req) {
        Reservation r = new Reservation();
        r.setCustomer(c);
        r.setDiningTable(t);
        r.setReservationDate(d);
        r.setStartTime(time);
        r.setDurationMinutes(dur);
        r.setGuests(guests);
        r.setStatus(s);
        r.setSpecialRequest(req);
        reservations.save(r);
    }
}
