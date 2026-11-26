package com.dineease.service;

import com.dineease.exception.ConflictException;
import com.dineease.exception.ResourceNotFoundException;
import com.dineease.model.Customer;
import com.dineease.repository.CustomerRepository;
import com.dineease.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository repo;
    private final ReservationRepository reservations;

    public CustomerService(CustomerRepository repo, ReservationRepository reservations) {
        this.repo = repo;
        this.reservations = reservations;
    }

    @Transactional(readOnly = true)
    public List<Customer> findAll(String q) {
        return (q == null || q.isBlank()) ? repo.findAllByOrderByNameAsc() : repo.search(q.trim());
    }

    @Transactional(readOnly = true)
    public Customer findById(Long id) {
        return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Customer not found with id " + id));
    }

    public Customer create(Customer c) {
        c.setId(null);
        c.setEmail(c.getEmail().trim());
        repo.findByEmailIgnoreCase(c.getEmail()).ifPresent(x -> {
            throw new ConflictException("A customer with email '" + x.getEmail() + "' already exists");
        });
        return repo.save(c);
    }

    public Customer update(Long id, Customer in) {
        Customer c = findById(id);
        String email = in.getEmail().trim();
        repo.findByEmailIgnoreCase(email).ifPresent(x -> {
            if (!x.getId().equals(id)) throw new ConflictException("A customer with email '" + email + "' already exists");
        });
        c.setName(in.getName());
        c.setEmail(email);
        c.setPhone(in.getPhone());
        c.setNotes(in.getNotes());
        return repo.save(c);
    }

    public void delete(Long id) {
        Customer c = findById(id);
        long used = reservations.countByCustomer_Id(id);
        if (used > 0) {
            throw new ConflictException("Cannot delete " + c.getName() + ": customer has " + used
                    + " reservation(s). Delete or cancel those first.");
        }
        repo.delete(c);
    }
}
