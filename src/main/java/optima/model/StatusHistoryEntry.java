package optima.model;

import java.time.LocalDateTime;

import optima.model.enums.RequestStatus;

public abstract class StatusHistoryEntry {
    protected long historyId;
    protected String itemNumber;
    protected RequestStatus oldStatus;
    protected RequestStatus newStatus;
    protected LocalDateTime changedAt = LocalDateTime.now();
    protected String remarks;
    protected UserAccount changedBy;

    protected StatusHistoryEntry(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by) {
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changedBy = by;
    }

    public long getHistoryId() { return historyId; } public void setHistoryId(long v) { this.historyId = v; }
    public String getItemNumber() { return itemNumber; } public void setItemNumber(String v) { this.itemNumber = v; }
    public RequestStatus getOldStatus() { return oldStatus; } public void setOldStatus(RequestStatus v) { this.oldStatus = v; }
    public RequestStatus getNewStatus() { return newStatus; } public void setNewStatus(RequestStatus v) { this.newStatus = v; }
    public LocalDateTime getChangedAt() { return changedAt; } public void setChangedAt(LocalDateTime v) { this.changedAt = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public UserAccount getChangedBy() { return changedBy; } public void setChangedBy(UserAccount v) { this.changedBy = v; }
}
