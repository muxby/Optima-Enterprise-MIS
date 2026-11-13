package optima.model;

import java.time.LocalDateTime;

public class ConfigHistory {
    private long historyId;
    private String configId;
    private String configKey;
    private String previousValue;
    private String newValue;
    private LocalDateTime changedAt = LocalDateTime.now();
    private String changeReason;
    private UserAccount changedBy;

    public ConfigHistory(String previousValue, String newValue, UserAccount by) {
        this.previousValue = previousValue;
        this.newValue = newValue;
        this.changedBy = by;
    }

    public long getHistoryId() { return historyId; } public void setHistoryId(long v) { this.historyId = v; }
    public String getConfigId() { return configId; } public void setConfigId(String v) { this.configId = v; }
    public String getConfigKey() { return configKey; } public void setConfigKey(String v) { this.configKey = v; }
    public String getPreviousValue() { return previousValue; } public void setPreviousValue(String v) { this.previousValue = v; }
    public String getNewValue() { return newValue; } public void setNewValue(String v) { this.newValue = v; }
    public LocalDateTime getChangedAt() { return changedAt; } public void setChangedAt(LocalDateTime v) { this.changedAt = v; }
    public String getChangeReason() { return changeReason; } public void setChangeReason(String v) { this.changeReason = v; }
    public UserAccount getChangedBy() { return changedBy; } public void setChangedBy(UserAccount v) { this.changedBy = v; }
}
