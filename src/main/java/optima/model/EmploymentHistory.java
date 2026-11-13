package optima.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class EmploymentHistory {
    private long historyId;
    private LocalDate effectiveDate;
    private String changeType;
    private String remarks;
    private LocalDateTime recordedAt = LocalDateTime.now();
    private Department oldDepartment;
    private Department newDepartment;
    private Designation oldDesignation;
    private Designation newDesignation;

    public EmploymentHistory(String changeType, LocalDate effectiveDate) {
        this.changeType = changeType;
        this.effectiveDate = effectiveDate;
    }

    public long getHistoryId() { return historyId; } public void setHistoryId(long v) { this.historyId = v; }
    public LocalDate getEffectiveDate() { return effectiveDate; } public void setEffectiveDate(LocalDate v) { this.effectiveDate = v; }
    public String getChangeType() { return changeType; } public void setChangeType(String v) { this.changeType = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public LocalDateTime getRecordedAt() { return recordedAt; } public void setRecordedAt(LocalDateTime v) { this.recordedAt = v; }
    public Department getOldDepartment() { return oldDepartment; } public void setOldDepartment(Department v) { this.oldDepartment = v; }
    public Department getNewDepartment() { return newDepartment; } public void setNewDepartment(Department v) { this.newDepartment = v; }
    public Designation getOldDesignation() { return oldDesignation; } public void setOldDesignation(Designation v) { this.oldDesignation = v; }
    public Designation getNewDesignation() { return newDesignation; } public void setNewDesignation(Designation v) { this.newDesignation = v; }
}
