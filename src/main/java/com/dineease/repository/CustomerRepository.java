package com.dineease.repository;

import com.dineease.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByEmailIgnoreCase(String email);

    @Query("select c from Customer c where lower(c.name) like lower(concat('%', :q, '%')) " +
           "or lower(c.email) like lower(concat('%', :q, '%')) or c.phone like concat('%', :q, '%') order by c.name")
    List<Customer> search(@Param("q") String q);

    List<Customer> findAllByOrderByNameAsc();
}
