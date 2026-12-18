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
