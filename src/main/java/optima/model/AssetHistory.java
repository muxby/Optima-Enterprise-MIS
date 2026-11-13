package optima.model;

import java.time.LocalDateTime;

import optima.model.enums.AssetStatus;

public class AssetHistory {
    private long historyId;
    private String eventType;
    private LocalDateTime eventDate = LocalDateTime.now();
    private AssetStatus oldStatus;
    private AssetStatus newStatus;
    private String remarks;
    private Asset asset;

    public AssetHistory(String eventType, AssetStatus oldStatus, AssetStatus newStatus) {
        this.eventType = eventType;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public long getHistoryId() { return historyId; } public void setHistoryId(long v) { this.historyId = v; }
    public String getEventType() { return eventType; } public void setEventType(String v) { this.eventType = v; }
    public LocalDateTime getEventDate() { return eventDate; } public void setEventDate(LocalDateTime v) { this.eventDate = v; }
    public AssetStatus getOldStatus() { return oldStatus; } public void setOldStatus(AssetStatus v) { this.oldStatus = v; }
    public AssetStatus getNewStatus() { return newStatus; } public void setNewStatus(AssetStatus v) { this.newStatus = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public Asset getAsset() { return asset; } public void setAsset(Asset v) { this.asset = v; }
}
