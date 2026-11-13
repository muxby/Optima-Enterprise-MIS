package optima.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Department {
    private String departmentId;
    private String departmentName;
    private String departmentCode;
    private String status = "Active";
    private LocalDateTime createdAt;
    private final List<Designation> designations = new ArrayList<>();

    public Department(String departmentId, String departmentName, String departmentCode) {
        this.departmentId = departmentId;
        this.departmentName = departmentName;
        this.departmentCode = departmentCode;
    }

    public boolean isActive() {
        return "Active".equalsIgnoreCase(status);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Department d && departmentId != null && departmentId.equals(d.departmentId);
    }

    @Override
    public int hashCode() {
        return departmentId == null ? 0 : departmentId.hashCode();
    }

    @Override
    public String toString() {
        return departmentName;
    }

    public String getDepartmentId() { return departmentId; } public void setDepartmentId(String v) { this.departmentId = v; }
    public String getDepartmentName() { return departmentName; } public void setDepartmentName(String v) { this.departmentName = v; }
    public String getDepartmentCode() { return departmentCode; } public void setDepartmentCode(String v) { this.departmentCode = v; }
    public String getStatus() { return status; } public void setStatus(String v) { this.status = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public List<Designation> getDesignations() { return designations; }
}
