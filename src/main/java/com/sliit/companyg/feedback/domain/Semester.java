package com.sliit.companyg.feedback.domain;

import java.time.LocalDate;

/**
 * Academic semester during which feedback sessions are conducted.
 */
public class Semester {

    private Long id;
    private String code;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean active;

    /**
     * Constructs a semester with validated date range.
     *
     * @param id        database identifier (null before persistence)
     * @param code      short semester code (e.g., "2026-S2")
     * @param name      human-readable semester name
     * @param startDate inclusive semester start date
     * @param endDate   inclusive semester end date (must not be before startDate)
     * @param active    whether this semester is currently active
     */
    public Semester(Long id, String code, String name, LocalDate startDate, LocalDate endDate, boolean active) {
        this.id = id;
        setCode(code);
        setName(name);
        setDateRange(startDate, endDate);
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Semester id must be positive");
        }
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public final void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Semester code must not be blank");
        }
        this.code = code.trim();
    }

    public String getName() {
        return name;
    }

    public final void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Semester name must not be blank");
        }
        this.name = name.trim();
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    /**
     * Validates and updates both semester boundary dates together.
     *
     * @param startDate non-null start date
     * @param endDate   non-null end date not before {@code startDate}
     */
    public final void setDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Semester startDate and endDate must not be null");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("Semester endDate must not be before startDate");
        }
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
