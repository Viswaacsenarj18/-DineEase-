package com.dineease.controller;

import com.dineease.model.DiningTable;
import com.dineease.service.ReservationService;
import com.dineease.service.TableService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/tables")
public class TableController {

    private final TableService service;
    private final ReservationService reservationService;

    public TableController(TableService service, ReservationService reservationService) {
        this.service = service;
        this.reservationService = reservationService;
    }

    @GetMapping
    public List<DiningTable> list(@RequestParam(required = false) String q) {
        return service.findAll(q);
    }

    @GetMapping("/{id}")
    public DiningTable get(@PathVariable Long id) {
        return service.findById(id);
    }

    /** GET /api/tables/available?date=2026-12-01&time=19:00&duration=90&guests=4[&excludeReservationId=5] */
    @GetMapping("/available")
    public List<DiningTable> available(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(pattern = "HH:mm") LocalTime time,
            @RequestParam(defaultValue = "90") int duration,
            @RequestParam(defaultValue = "1") int guests,
            @RequestParam(required = false) Long excludeReservationId) {
        return reservationService.availableTables(date, time, duration, guests, excludeReservationId);
    }

    @PostMapping
    public ResponseEntity<DiningTable> create(@Valid @RequestBody DiningTable table) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(table));
    }

    @PutMapping("/{id}")
    public DiningTable update(@PathVariable Long id, @Valid @RequestBody DiningTable table) {
        return service.update(id, table);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
