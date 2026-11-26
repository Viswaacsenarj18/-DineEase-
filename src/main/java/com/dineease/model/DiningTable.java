package com.dineease.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;

@Entity
@Table(name = "dining_tables")
public class DiningTable {

    public enum Status { AVAILABLE, OUT_OF_SERVICE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Table number is required")
    @Size(max = 20)
    @Column(name = "table_number", nullable = false, unique = true, length = 20)
    private String tableNumber;

    @NotNull(message = "Capacity is required")
    @Min(value = 1, message = "Capacity must be at least 1")
    @Max(value = 30, message = "Capacity cannot exceed 30")
    @Column(nullable = false)
    private Integer capacity;

    @NotBlank(message = "Location is required")
    @Size(max = 30)
    @Column(nullable = false, length = 30)
    private String location; // Indoor, Outdoor, Rooftop, Private Room ...

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.AVAILABLE;

    public DiningTable() {}

    public DiningTable(String tableNumber, Integer capacity, String location) {
        this.tableNumber = tableNumber;
        this.capacity = capacity;
        this.location = location;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTableNumber() { return tableNumber; }
    public void setTableNumber(String tableNumber) { this.tableNumber = tableNumber; }
    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status == null ? Status.AVAILABLE : status; }
}
