package optima.controller;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import optima.dao.SystemConfigDAO;
import optima.model.ConfigHistory;
import optima.model.SettingChange;
import optima.model.SystemConfig;
import optima.model.UserAccount;
import optima.service.ConfigurationManager;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** GRASP Controller for UC-02 Configure System Settings. */
public class ConfigurationController extends UseCaseController {
    private final SystemConfigDAO configDAO = new SystemConfigDAO();
    private final ConfigurationManager cfg = ConfigurationManager.getInstance();
    private final List<SettingChange> pendingChanges = new ArrayList<>();
    private String currentGroup;
    private String changeReason = "Updated by administrator";

    public ConfigurationController(UserAccount currentUser) {
        super(currentUser);
    }

    public Map<String, List<SystemConfig>> openConfiguration() {
        requirePermission(Modules.CONFIGURATION, Modules.VIEW);
        return configDAO.findAllGrouped();
    }

    public List<SystemConfig> selectSettingsGroup(String group) {
        requirePermission(Modules.CONFIGURATION, Modules.VIEW);
        pendingChanges.clear();
        currentGroup = group;
        cfg.reload();
        return cfg.getGroup(group);
    }

    public void setChangeReason(String reason) {
        this.changeReason = blank(reason) ? "Updated by administrator" : reason.trim();
    }

    public ValidationResult editSettings(List<SettingChange> additions, List<SettingChange> changes,
                                         List<SettingChange> retirements) {
        requirePermission(Modules.CONFIGURATION, Modules.UPDATE);
        pendingChanges.clear();
        ValidationResult result = new ValidationResult();
        if (currentGroup == null) {
            result.addError("group", "Select a settings group first.");
            return result;
        }
        List<SettingChange> all = new ArrayList<>();
        all.addAll(additions);
        all.addAll(changes);
        all.addAll(retirements);
        if (all.isEmpty()) {
            result.addError("settings", "There are no changes to save.");
        }
        Set<String> newKeys = new HashSet<>();
        for (SettingChange change : all) {
            String key = change.getConfigKey() == null ? "" : change.getConfigKey().trim();
            switch (change.getAction()) {
                case ADD:
                    if (key.isEmpty()) {
                        result.addError("name", "A new setting needs a name.");
                    } else if (!newKeys.add(key.toLowerCase()) || configDAO.findByKey(key) != null) {
                        result.addError(key, "A setting with this name already exists (names must be unique).");
                    } else if (blank(change.getNewValue())) {
                        result.addError(key, "A value is required.");
                    } else {
                        change.setSetting(new SystemConfig(null, key, null, currentGroup, "TEXT"));
                    }
                    break;
                case EDIT:
                    SystemConfig setting = cfg.getSetting(key);
                    if (setting == null) {
                        result.addError(key, "This setting no longer exists.");
                    } else if (!setting.validate(change.getNewValue())) {
                        result.addError(key, describeRule(setting));
                    } else {
                        change.setSetting(setting);
                    }
                    break;
                default:
                    SystemConfig retiring = cfg.getSetting(key);
                    if (retiring == null) {
                        result.addError(key, "This setting no longer exists.");
                    } else if (configDAO.isReferencedByOpenRecords(key)) {
                        result.addError(key, "Cannot be retired while open records still reference it.");
                    } else {
                        change.setSetting(retiring);
                    }
            }
        }
        if (result.isValid()) {
            pendingChanges.addAll(all);
        } else {
            flagInvalidFields(result);
        }
        return result;
    }

    private static String describeRule(SystemConfig setting) {
        switch (setting.getDataType()) {
            case "INT":
                return "Must be a positive whole number.";
            case "DECIMAL":
                return "Must be a positive amount.";
            case "TIME":
                return "Must be a time such as 09:15.";
            case "TIME_RANGE":
                return "Must be office hours such as 09:00-18:00 with the start before the end.";
            case "LIST":
                return "Must be a comma-separated list of unique, non-empty names.";
            default:
                return "A value is required.";
        }
    }

    public OperationResult confirmChanges() {
        requirePermission(Modules.CONFIGURATION, Modules.UPDATE);
        if (pendingChanges.isEmpty()) {
            return OperationResult.fail("There are no validated changes to save.");
        }
        tx.begin();
        try {
            for (SettingChange change : pendingChanges) {
                SystemConfig setting = change.getSetting();
                ConfigHistory h;
                switch (change.getAction()) {
                    case ADD:
                        configDAO.save(setting);
                        h = setting.changeValue(change.getNewValue(), currentUser, "Added: " + changeReason);
                        break;
                    case EDIT:
                        h = setting.changeValue(change.getNewValue(), currentUser, changeReason);
                        break;
                    default:
                        h = setting.retire(currentUser, "Retired: " + changeReason);
                }
                configDAO.update(setting);
                configDAO.saveHistory(h);
            }
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            cfg.reload();
            throw e;
        }
        int count = pendingChanges.size();
        pendingChanges.clear();
        cfg.reload();
        audit.record(currentUser, "CONFIG_CHANGE", "SystemConfig", currentGroup, count + " setting(s) changed");
        return OperationResult.ok(currentGroup, Map.of("changes", count));
    }

    /** True when the administrator is finished (no validated changes are waiting to be confirmed). */
    public boolean selectNextGroupOrFinish() {
        boolean finished = pendingChanges.isEmpty();
        pendingChanges.clear();
        currentGroup = null;
        return finished;
    }

    public List<ConfigHistory> getRecentHistory() {
        return configDAO.findRecentHistory(50);
    }
}
