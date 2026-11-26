package com.dineease.dto;

import com.dineease.model.Reservation;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

public record ReservationRequest(
        @NotNull(message = "Customer is required") Long customerId,
        @NotNull(message = "Table is required") Long tableId,
        @NotNull(message = "Date is required") LocalDate reservationDate,
        @NotNull(message = "Start time is required") @JsonFormat(pattern = "HH:mm") LocalTime startTime,
        @NotNull(message = "Duration is required")
        @Min(value = 30, message = "Minimum duration is 30 minutes")
        @Max(value = 240, message = "Maximum duration is 240 minutes") Integer durationMinutes,
        @NotNull(message = "Number of guests is required")
        @Min(value = 1, message = "At least 1 guest") Integer guests,
        Reservation.Status status,
        @Size(max = 255, message = "Special request is too long") String specialRequest
) {}
