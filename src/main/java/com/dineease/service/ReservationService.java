package com.dineease.service;

import com.dineease.dto.ReservationRequest;
import com.dineease.exception.BadRequestException;
import com.dineease.exception.ConflictException;
import com.dineease.exception.ResourceNotFoundException;
import com.dineease.model.Customer;
import com.dineease.model.DiningTable;
import com.dineease.model.Reservation;
import com.dineease.model.Reservation.Status;
import com.dineease.repository.CustomerRepository;
import com.dineease.repository.DiningTableRepository;
import com.dineease.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class ReservationService {

    /** Statuses that occupy a table (cancelled / completed bookings free it). */
    public static final Set<Status> ACTIVE = EnumSet.of(Status.PENDING, Status.CONFIRMED, Status.SEATED);

    private static final LocalTime OPENING = LocalTime.of(10, 0);
    private static final LocalTime LAST_SEATING = LocalTime.of(22, 0);

    private final ReservationRepository repo;
    private final CustomerRepository customers;
    private final DiningTableRepository tables;

    public ReservationService(ReservationRepository repo, CustomerRepository customers, DiningTableRepository tables) {
        this.repo = repo;
        this.customers = customers;
        this.tables = tables;
    }

    @Transactional(readOnly = true)
    public List<Reservation> findAll(LocalDate date, Status status) {
        return repo.filter(date, status);
    }

    @Transactional(readOnly = true)
    public Reservation findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id " + id));
    }

    public Reservation create(ReservationRequest req) {
        Reservation r = new Reservation();
        apply(r, req, true);
        return repo.save(r);
    }

    public Reservation update(Long id, ReservationRequest req) {
        Reservation r = findById(id);
        boolean slotChanged = !r.getReservationDate().equals(req.reservationDate())
                || !r.getStartTime().equals(req.startTime());
        apply(r, req, slotChanged);
        return repo.save(r);
    }

    public Reservation updateStatus(Long id, Status status) {
        Reservation r = findById(id);
        if (ACTIVE.contains(status) && !ACTIVE.contains(r.getStatus())) {
            ensureNoOverlap(r.getDiningTable().getId(), r.getReservationDate(), r.getStartTime(),
                    r.getDurationMinutes(), r.getId());
        }
        r.setStatus(status);
        return repo.save(r);
    }

    public void delete(Long id) {
        repo.delete(findById(id));
    }

    /** Tables that are in service, big enough and free for the requested slot. */
    @Transactional(readOnly = true)
    public List<DiningTable> availableTables(LocalDate date, LocalTime start, int duration, int guests, Long ignoreReservationId) {
        return tables.findAllByOrderByTableNumberAsc().stream()
                .filter(t -> t.getStatus() == DiningTable.Status.AVAILABLE)
                .filter(t -> t.getCapacity() >= guests)
                .filter(t -> !hasOverlap(t.getId(), date, start, duration, ignoreReservationId))
                .toList();
    }

    // ---------------------------------------------------------------- helpers

    private void apply(Reservation r, ReservationRequest req, boolean validateDate) {
        Customer customer = customers.findById(req.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id " + req.customerId()));
        DiningTable table = tables.findById(req.tableId())
                .orElseThrow(() -> new ResourceNotFoundException("Table not found with id " + req.tableId()));

        if (validateDate && req.reservationDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Reservation date cannot be in the past");
        }
        LocalTime start = req.startTime();
        if (start.isBefore(OPENING) || start.isAfter(LAST_SEATING)) {
            throw new BadRequestException("Restaurant timings: first seating 10:00, last seating 22:00");
        }
        if (!start.plusMinutes(req.durationMinutes()).isAfter(start)) {
            throw new BadRequestException("Reservation must end before midnight");
        }
        if (table.getStatus() == DiningTable.Status.OUT_OF_SERVICE) {
            throw new BadRequestException("Table " + table.getTableNumber() + " is out of service");
        }
        if (req.guests() > table.getCapacity()) {
            throw new BadRequestException("Table " + table.getTableNumber() + " seats only " + table.getCapacity()
                    + " guests (requested " + req.guests() + ")");
        }

        Status status = req.status() == null ? (r.getStatus() == null ? Status.PENDING : r.getStatus()) : req.status();
        if (ACTIVE.contains(status)) {
            ensureNoOverlap(table.getId(), req.reservationDate(), start, req.durationMinutes(), r.getId());
        }

        r.setCustomer(customer);
        r.setDiningTable(table);
        r.setReservationDate(req.reservationDate());
        r.setStartTime(start);
        r.setDurationMinutes(req.durationMinutes());
        r.setGuests(req.guests());
        r.setStatus(status);
        r.setSpecialRequest(req.specialRequest() == null || req.specialRequest().isBlank() ? null : req.specialRequest().trim());
    }

    private void ensureNoOverlap(Long tableId, LocalDate date, LocalTime start, int duration, Long ignoreId) {
        if (hasOverlap(tableId, date, start, duration, ignoreId)) {
            throw new ConflictException("This table is already booked for an overlapping time on " + date
                    + ". Choose another table or time.");
        }
    }

    private boolean hasOverlap(Long tableId, LocalDate date, LocalTime start, int duration, Long ignoreId) {
        LocalTime end = start.plusMinutes(duration);
        return repo.findByDiningTable_IdAndReservationDateAndStatusIn(tableId, date, ACTIVE).stream()
                .filter(x -> ignoreId == null || !x.getId().equals(ignoreId))
                .anyMatch(x -> start.isBefore(x.getEndTime()) && x.getStartTime().isBefore(end));
    }
}
