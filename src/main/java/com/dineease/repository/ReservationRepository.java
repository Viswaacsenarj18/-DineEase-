package com.dineease.repository;

import com.dineease.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query("select r from Reservation r where (:date is null or r.reservationDate = :date) " +
           "and (:status is null or r.status = :status) " +
           "order by r.reservationDate desc, r.startTime desc")
    List<Reservation> filter(@Param("date") LocalDate date, @Param("status") Reservation.Status status);

    List<Reservation> findByDiningTable_IdAndReservationDateAndStatusIn(
            Long tableId, LocalDate date, Collection<Reservation.Status> statuses);

    List<Reservation> findByReservationDateAndStatusIn(LocalDate date, Collection<Reservation.Status> statuses);

    long countByCustomer_Id(Long customerId);

    long countByDiningTable_Id(Long tableId);

    long countByReservationDate(LocalDate date);

    long countByStatus(Reservation.Status status);

    long countByReservationDateGreaterThanEqualAndStatusIn(LocalDate date, Collection<Reservation.Status> statuses);
}
