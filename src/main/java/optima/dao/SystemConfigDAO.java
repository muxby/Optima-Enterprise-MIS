package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import optima.model.ConfigHistory;
import optima.model.SystemConfig;

public class SystemConfigDAO extends JdbcRepository<SystemConfig, String> {
    public SystemConfigDAO() {
        super("system_config", "config_id");
    }

    @Override
    protected SystemConfig mapRow(ResultSet rs) throws SQLException {
        SystemConfig c = new SystemConfig(rs.getString("config_id"), rs.getString("config_key"),
                rs.getString("config_value"), rs.getString("category"), rs.getString("data_type"));
        c.setUpdatedAt(dateTime(rs, "updated_at"));
        c.setActive(rs.getBoolean("is_active"));
        return c;
    }

    /** Active settings grouped by category (Organisation, Facilities, Requests, Attendance, Finance). */
    public Map<String, List<SystemConfig>> findAllGrouped() {
        Map<String, List<SystemConfig>> groups = new LinkedHashMap<>();
        for (SystemConfig c : query(baseSelect() + " where t.is_active order by t.category, t.config_key", this::mapRow)) {
            groups.computeIfAbsent(c.getCategory(), k -> new ArrayList<>()).add(c);
        }
        return groups;
    }

    /** Looks a key up whether or not it is active (used for the unique-name rule). */
    public SystemConfig findByKey(String configKey) {
        return queryOne(baseSelect() + " where lower(t.config_key) = lower(?)", this::mapRow, configKey);
    }

    /** A request category (ROUTING.x) may not be retired while open requests still use it. */
    public boolean isReferencedByOpenRecords(String configKey) {
        if (configKey != null && configKey.startsWith("ROUTING.")) {
            return exists("select 1 from request where category = ? and status in ('PENDING', 'IN_REVIEW') limit 1",
                    configKey.substring("ROUTING.".length()));
        }
        return false;
    }

    @Override
    public void save(SystemConfig c) {
        if (c.getConfigId() == null) {
            c.setConfigId("CFG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        }
        execute("insert into system_config (config_id, config_key, config_value, category, data_type, updated_at, "
                + "is_active) values (?, ?, ?, ?, ?, ?, ?)", c.getConfigId(), c.getConfigKey(), c.getConfigValue(),
                c.getCategory(), c.getDataType(), c.getUpdatedAt(), c.isActive());
    }

    @Override
    public void update(SystemConfig c) {
        execute("update system_config set config_value = ?, updated_at = ?, is_active = ? where config_id = ?",
                c.getConfigValue(), c.getUpdatedAt(), c.isActive(), c.getConfigId());
    }

    public void saveHistory(ConfigHistory h) {
        h.setHistoryId(insertReturningId("insert into config_history (config_id, previous_value, new_value, changed_at, "
                + "change_reason, changed_by) values (?, ?, ?, ?, ?, ?) returning history_id",
                h.getConfigId(), h.getPreviousValue(), h.getNewValue(), h.getChangedAt(), h.getChangeReason(),
                username(h.getChangedBy())));
    }

    public List<ConfigHistory> findRecentHistory(int limit) {
        return query("select h.*, c.config_key from config_history h join system_config c on c.config_id = h.config_id "
                + "order by h.changed_at desc limit ?", rs -> {
                    ConfigHistory h = new ConfigHistory(rs.getString("previous_value"), rs.getString("new_value"),
                            userRef(rs.getString("changed_by")));
                    h.setHistoryId(rs.getLong("history_id"));
                    h.setConfigId(rs.getString("config_id"));
                    h.setConfigKey(rs.getString("config_key"));
                    h.setChangedAt(dateTime(rs, "changed_at"));
                    h.setChangeReason(rs.getString("change_reason"));
                    return h;
                }, limit);
    }
}
