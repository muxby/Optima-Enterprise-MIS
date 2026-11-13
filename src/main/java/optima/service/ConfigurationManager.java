package optima.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import optima.dao.SystemConfigDAO;
import optima.model.SystemConfig;

/** GRASP Pure Fabrication + Singleton: caches the system settings for every module. */
public final class ConfigurationManager {
    private static ConfigurationManager instance;
    private Map<String, SystemConfig> cache;
    private final SystemConfigDAO configDAO = new SystemConfigDAO();

    private ConfigurationManager() {
    }

    public static synchronized ConfigurationManager getInstance() {
        if (instance == null) {
            instance = new ConfigurationManager();
        }
        return instance;
    }

    private Map<String, SystemConfig> cache() {
        if (cache == null) {
            reload();
        }
        return cache;
    }

    /** The active setting's value, or null when the key is unknown or retired. */
    public String getValue(String key) {
        SystemConfig c = cache().get(key);
        return c == null ? null : c.getConfigValue();
    }

    public BigDecimal getDecimal(String key) {
        String v = getValue(key);
        try {
            return v == null ? null : new BigDecimal(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public int getInt(String key) {
        String v = getValue(key);
        try {
            return v == null ? 0 : Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Comma-separated LIST setting as trimmed values. */
    public List<String> getList(String key) {
        List<String> values = new ArrayList<>();
        String v = getValue(key);
        if (v != null) {
            for (String item : v.split(",")) {
                if (!item.isBlank()) {
                    values.add(item.trim());
                }
            }
        }
        return values;
    }

    public SystemConfig getSetting(String key) {
        return cache().get(key);
    }

    public List<SystemConfig> getGroup(String group) {
        List<SystemConfig> settings = new ArrayList<>();
        for (SystemConfig c : cache().values()) {
            if (c.getCategory().equalsIgnoreCase(group)) {
                settings.add(c);
            }
        }
        settings.sort(Comparator.comparing(SystemConfig::getConfigKey));
        return settings;
    }

    public void reload() {
        Map<String, SystemConfig> fresh = new LinkedHashMap<>();
        for (List<SystemConfig> group : configDAO.findAllGrouped().values()) {
            for (SystemConfig c : group) {
                fresh.put(c.getConfigKey(), c);
            }
        }
        cache = fresh;
    }
}
