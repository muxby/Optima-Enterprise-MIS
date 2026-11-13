package optima.model;

import optima.model.enums.ChangeAction;

/** One requested addition, edit or retirement of a setting (UC-02). */
public class SettingChange {
    private String configKey;
    private String newValue;
    private ChangeAction action;
    private SystemConfig setting;

    public SettingChange(String configKey, String newValue, ChangeAction action) {
        this.configKey = configKey;
        this.newValue = newValue;
        this.action = action;
    }

    public String getConfigKey() { return configKey; } public void setConfigKey(String v) { this.configKey = v; }
    public String getNewValue() { return newValue; } public void setNewValue(String v) { this.newValue = v; }
    public ChangeAction getAction() { return action; } public void setAction(ChangeAction v) { this.action = v; }
    public SystemConfig getSetting() { return setting; } public void setSetting(SystemConfig v) { this.setting = v; }
}
