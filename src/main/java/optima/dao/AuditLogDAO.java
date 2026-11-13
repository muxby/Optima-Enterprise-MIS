package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import optima.model.AuditLog;

public class AuditLogDAO extends JdbcRepository<AuditLog, Long> {
    public AuditLogDAO() {
        super("audit_log", "audit_id");
    }

    @Override
    protected AuditLog mapRow(ResultSet rs) throws SQLException {
        AuditLog a = new AuditLog(userRef(rs.getString("actor")), rs.getString("action"),
                rs.getString("entity_type"), rs.getString("entity_id"));
        a.setAuditId(rs.getLong("audit_id"));
        a.setTimestamp(dateTime(rs, "timestamp"));
        a.setDetails(rs.getString("details"));
        a.setSourceModule(rs.getString("source_module"));
        return a;
    }

    @Override
    public void save(AuditLog a) {
        a.setAuditId(insertReturningId("insert into audit_log (actor, action, entity_type, entity_id, \"timestamp\", "
                + "details, source_module) values (?, ?, ?, ?, ?, ?, ?) returning audit_id",
                username(a.getActor()), a.getAction(), a.getEntityType(), a.getEntityId(), a.getTimestamp(),
                a.getDetails(), a.getSourceModule()));
    }

    /** Any filter may be null / blank. Newest entries first, at most 500. */
    public List<AuditLog> findByFilter(String user, String action, LocalDate from, LocalDate to) {
        StringBuilder sql = new StringBuilder(baseSelect() + " where true");
        List<Object> params = new ArrayList<>();
        if (user != null && !user.isBlank()) {
            sql.append(" and lower(t.actor) like lower(?)");
            params.add("%" + user.trim() + "%");
        }
        if (action != null && !action.isBlank()) {
            sql.append(" and lower(t.action) like lower(?)");
            params.add("%" + action.trim() + "%");
        }
        if (from != null) {
            sql.append(" and t.\"timestamp\" >= ?");
            params.add(from.atStartOfDay());
        }
        if (to != null) {
            sql.append(" and t.\"timestamp\" < ?");
            params.add(to.plusDays(1).atStartOfDay());
        }
        sql.append(" order by t.\"timestamp\" desc limit 500");
        return query(sql.toString(), this::mapRow, params.toArray());
    }
}
