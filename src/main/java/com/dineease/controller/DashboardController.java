package com.dineease.controller;

import com.dineease.model.DiningTable;
import com.dineease.model.Reservation;
import com.dineease.repository.CustomerRepository;
import com.dineease.repository.DiningTableRepository;
import com.dineease.repository.ReservationRepository;
import com.dineease.service.ReservationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DiningTableRepository tables;
    private final CustomerRepository customers;
    private final ReservationRepository reservations;

    public DashboardController(DiningTableRepository tables, CustomerRepository customers, ReservationRepository reservations) {
        this.tables = tables;
        this.customers = customers;
        this.reservations = reservations;
    }

    @GetMapping
    public Map<String, Object> stats() {
        LocalDate today = LocalDate.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalTables", tables.count());
        m.put("tablesInService", tables.findAll().stream().filter(t -> t.getStatus() == DiningTable.Status.AVAILABLE).count());
        m.put("totalCustomers", customers.count());
        m.put("totalReservations", reservations.count());
        m.put("todayReservations", reservations.countByReservationDate(today));
        m.put("upcomingReservations",
                reservations.countByReservationDateGreaterThanEqualAndStatusIn(today, ReservationService.ACTIVE));
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (Reservation.Status s : Reservation.Status.values()) byStatus.put(s.name(), reservations.countByStatus(s));
        m.put("byStatus", byStatus);
        return m;
    }
}
