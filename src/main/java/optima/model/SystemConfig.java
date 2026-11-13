package optima.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** GRASP Information Expert + Creator: validates its own value and creates its ConfigHistory entries. */
public class SystemConfig {
    private String configId;
    private String configKey;
    private String configValue;
    private String category;
    private String dataType = "TEXT";
    private LocalDateTime updatedAt = LocalDateTime.now();
    private boolean active = true;
    private final List<ConfigHistory> history = new ArrayList<>();

    public SystemConfig(String configId, String configKey, String configValue, String category, String dataType) {
        this.configId = configId;
        this.configKey = configKey;
        this.configValue = configValue;
        this.category = category;
        this.dataType = dataType == null ? "TEXT" : dataType;
    }

    /** Checks the rule of this setting's data type: positive limits, start before end, non-empty names. */
    public boolean validate(String newValue) {
        if (newValue == null || newValue.isBlank()) {
            return false;
        }
        String v = newValue.trim();
        try {
            switch (dataType) {
                case "INT":
                    return Integer.parseInt(v) > 0;
                case "DECIMAL":
                    return new BigDecimal(v).signum() > 0;
                case "TIME":
                    LocalTime.parse(v);
                    return true;
                case "TIME_RANGE":
                    String[] parts = v.split("-");
                    return parts.length == 2 && LocalTime.parse(parts[0].trim()).isBefore(LocalTime.parse(parts[1].trim()));
                case "LIST":
                    List<String> seen = new ArrayList<>();
                    for (String item : v.split(",")) {
                        String name = item.trim().toLowerCase();
                        if (name.isEmpty() || seen.contains(name)) {
                            return false; // empty or duplicate name
                        }
                        seen.add(name);
                    }
                    return true;
                default:
                    return true;
            }
        } catch (RuntimeException e) {
            return false;
        }
    }

    public ConfigHistory changeValue(String newValue, UserAccount by, String reason) {
        ConfigHistory h = new ConfigHistory(configValue, newValue, by);
        h.setConfigId(configId);
        h.setConfigKey(configKey);
        h.setChangeReason(reason);
        history.add(h);
        this.configValue = newValue == null ? null : newValue.trim();
        this.updatedAt = LocalDateTime.now();
        return h;
    }

    /** Retiring keeps the row (and its history) but removes it from use. */
    public ConfigHistory retire(UserAccount by, String reason) {
        ConfigHistory h = changeValue(configValue, by, reason);
        this.active = false;
        return h;
    }

    public String getConfigId() { return configId; } public void setConfigId(String v) { this.configId = v; }
    public String getConfigKey() { return configKey; } public void setConfigKey(String v) { this.configKey = v; }
    public String getConfigValue() { return configValue; } public void setConfigValue(String v) { this.configValue = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public String getDataType() { return dataType; } public void setDataType(String v) { this.dataType = v; }
    public LocalDateTime getUpdatedAt() { return updatedAt; } public void setUpdatedAt(LocalDateTime v) { this.updatedAt = v; }
    public boolean isActive() { return active; } public void setActive(boolean v) { this.active = v; }
    public List<ConfigHistory> getHistory() { return history; }
}
