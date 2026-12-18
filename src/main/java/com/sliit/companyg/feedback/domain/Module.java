package com.sliit.companyg.feedback.domain;

/**
 * Academic course module evaluated through student feedback.
 */
public class Module {

    private Long id;
    private String code;
    private String name;
    private int level;
    private String department;
    private boolean active;

    /**
     * Constructs a course module with validated attributes.
     *
     * @param id         database identifier (null before persistence)
     * @param code       unique module code (e.g., "EC2493")
     * @param name       module title
     * @param level      academic year level (1 to 4)
     * @param department owning academic department
     * @param active     whether the module is active
     */
    public Module(Long id, String code, String name, int level, String department, boolean active) {
        this.id = id;
        setCode(code);
        setName(name);
        setLevel(level);
        setDepartment(department);
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        if (id != null && id <= 0) {
            throw new IllegalArgumentException("Module id must be positive");
        }
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public final void setCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Module code must not be blank");
        }
        this.code = code.trim().toUpperCase();
    }

    public String getName() {
        return name;
    }

    public final void setName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Module name must not be blank");
        }
        this.name = name.trim();
    }

    public int getLevel() {
        return level;
    }

    public final void setLevel(int level) {
        if (level < 1 || level > 4) {
            throw new IllegalArgumentException("Module level must be between 1 and 4");
        }
        this.level = level;
    }

    public String getDepartment() {
        return department;
    }

    public final void setDepartment(String department) {
        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException("Department must not be blank");
        }
        this.department = department.trim();
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
