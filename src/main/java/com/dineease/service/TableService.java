package com.dineease.service;

import com.dineease.exception.ConflictException;
import com.dineease.exception.ResourceNotFoundException;
import com.dineease.model.DiningTable;
import com.dineease.repository.DiningTableRepository;
import com.dineease.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class TableService {

    private final DiningTableRepository repo;
    private final ReservationRepository reservations;

    public TableService(DiningTableRepository repo, ReservationRepository reservations) {
        this.repo = repo;
        this.reservations = reservations;
    }

    @Transactional(readOnly = true)
    public List<DiningTable> findAll(String q) {
        return (q == null || q.isBlank()) ? repo.findAllByOrderByTableNumberAsc() : repo.search(q.trim());
    }

    @Transactional(readOnly = true)
    public DiningTable findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Table not found with id " + id));
    }

    public DiningTable create(DiningTable t) {
        t.setId(null);
        t.setTableNumber(t.getTableNumber().trim());
        repo.findByTableNumberIgnoreCase(t.getTableNumber()).ifPresent(x -> {
            throw new ConflictException("Table number '" + x.getTableNumber() + "' already exists");
        });
        return repo.save(t);
    }

    public DiningTable update(Long id, DiningTable in) {
        DiningTable t = findById(id);
        String number = in.getTableNumber().trim();
        repo.findByTableNumberIgnoreCase(number).ifPresent(x -> {
            if (!x.getId().equals(id)) throw new ConflictException("Table number '" + number + "' already exists");
        });
        t.setTableNumber(number);
        t.setCapacity(in.getCapacity());
        t.setLocation(in.getLocation());
        t.setStatus(in.getStatus());
        return repo.save(t);
    }

    public void delete(Long id) {
        DiningTable t = findById(id);
        long used = reservations.countByDiningTable_Id(id);
        if (used > 0) {
            throw new ConflictException("Cannot delete table " + t.getTableNumber() + ": it has " + used
                    + " reservation(s). Mark it OUT_OF_SERVICE instead, or delete those reservations first.");
        }
        repo.delete(t);
    }
}
