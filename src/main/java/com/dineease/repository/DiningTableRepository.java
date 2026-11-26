package com.dineease.repository;

import com.dineease.model.DiningTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    Optional<DiningTable> findByTableNumberIgnoreCase(String tableNumber);

    @Query("select t from DiningTable t where lower(t.tableNumber) like lower(concat('%', :q, '%')) " +
           "or lower(t.location) like lower(concat('%', :q, '%')) order by t.tableNumber")
    List<DiningTable> search(@Param("q") String q);

    List<DiningTable> findAllByOrderByTableNumberAsc();
}
