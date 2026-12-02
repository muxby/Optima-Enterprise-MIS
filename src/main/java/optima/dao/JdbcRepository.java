package optima.dao;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import optima.model.UserAccount;
import optima.service.TransactionManager;

/**
 * GRASP Pure Fabrication: hides JDBC / SQLite from the rest of the system. Subclasses map rows
 * to objects (mapRow) and are the Information Experts for their own queries.
 */
public abstract class JdbcRepository<T, ID> implements Repository<T, ID> {
    protected final DatabaseConnection db = DatabaseConnection.getInstance();
    protected final String tableName;
    protected final String idColumn;

    @FunctionalInterface
    protected interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    protected JdbcRepository(String tableName, String idColumn) {
        this.tableName = tableName;
        this.idColumn = idColumn;
    }

    /** SELECT ... FROM table t (plus joins) that mapRow understands. */
    protected String baseSelect() {
        return "select t.* from " + tableName + " t";
    }

    @Override
    public T findById(ID id) {
        return queryOne(baseSelect() + " where t." + idColumn + " = ?", this::mapRow, id);
    }

    @Override
    public List<T> findAll() {
        return query(baseSelect() + " order by t." + idColumn, this::mapRow);
    }

    @Override
    public void save(T entity) {
        throw new UnsupportedOperationException(tableName + " rows cannot be inserted through this repository");
    }

    @Override
    public void update(T entity) {
        throw new UnsupportedOperationException(tableName + " rows cannot be updated through this repository");
    }

    protected abstract T mapRow(ResultSet rs) throws SQLException;

    // ------------------------------------------------------------------ JDBC helpers

    protected <R> List<R> query(String sql, RowMapper<R> mapper, Object... params) {
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<R> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapper.map(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Database query failed", e);
        }
    }

    protected <R> R queryOne(String sql, RowMapper<R> mapper, Object... params) {
        List<R> list = query(sql, mapper, params);
        return list.isEmpty() ? null : list.get(0);
    }

    protected boolean exists(String sql, Object... params) {
        return queryOne(sql, rs -> Boolean.TRUE, params) != null;
    }

    protected int execute(String sql, Object... params) {
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Database update failed", e);
        }
    }

    /** Runs an INSERT ... RETURNING id statement and returns the generated key. */
    protected long insertReturningId(String sql, Object... params) {
        Long id = queryOne(sql, rs -> rs.getLong(1), params);
        return id == null ? 0 : id;
    }

    /** Generic rows (column label -> value) for read-only listings such as report drill-downs. */
    protected List<Map<String, Object>> rows(String sql, Object... params) {
        return query(sql, rs -> {
            ResultSetMetaData md = rs.getMetaData();
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                row.put(md.getColumnLabel(i), rs.getObject(i));
            }
            return row;
        }, params);
    }

    /** Runs the work atomically; joins the caller's transaction when one is already open. */
    protected void inTransaction(Runnable work) {
        TransactionManager tx = new TransactionManager();
        tx.begin();
        try {
            work.run();
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
    }

    private void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            if (p == null) {
                ps.setNull(i + 1, Types.NULL);
            } else if (p instanceof Enum<?> e) {
                ps.setString(i + 1, e.name());
            } else if (p instanceof LocalDate || p instanceof LocalTime || p instanceof LocalDateTime) {
                ps.setString(i + 1, p.toString());
            } else if (p instanceof Boolean b) {
                ps.setInt(i + 1, b ? 1 : 0);
            } else if (p instanceof BigDecimal bd) {
                ps.setBigDecimal(i + 1, bd);
            } else {
                ps.setObject(i + 1, p);
            }
        }
    }

    // ------------------------------------------------------------------ mapping helpers

    protected static LocalDate date(ResultSet rs, String column) throws SQLException {
        String s = rs.getString(column);
        if (s == null || s.isBlank()) {
            return null;
        }
        String trimmed = s.trim();
        return LocalDate.parse(trimmed.length() > 10 ? trimmed.substring(0, 10) : trimmed);
    }

    protected static LocalTime time(ResultSet rs, String column) throws SQLException {
        String s = rs.getString(column);
        return (s == null || s.isBlank()) ? null : LocalTime.parse(s.trim());
    }

    protected static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        String s = rs.getString(column);
        if (s == null || s.isBlank()) {
            return null;
        }
        return LocalDateTime.parse(s.trim().replace(' ', 'T'));
    }

    protected static <E extends Enum<E>> E enumOf(Class<E> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }

    /** A lightweight account reference for "changed by / recorded by" columns. */
    protected static UserAccount userRef(String username) {
        return username == null ? null : new UserAccount(username, null, null);
    }

    protected static String username(UserAccount account) {
        return account == null ? null : account.getUsername();
    }
}
