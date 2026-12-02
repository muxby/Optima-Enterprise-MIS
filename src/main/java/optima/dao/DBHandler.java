package optima.dao;

import java.math.BigDecimal;
import java.sql.Connection;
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

/**
 * GRASP Pure Fabrication (Singleton): Deliverable 5 database handler wrapping SQLite JDBC
 * execution via DatabaseConnection.
 */
public final class DBHandler {
    private static DBHandler instance;
    private final DatabaseConnection connection = DatabaseConnection.getInstance();

    private DBHandler() {
    }

    public static synchronized DBHandler getInstance() {
        if (instance == null) {
            instance = new DBHandler();
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        return connection.getConnection();
    }

    public List<Map<String, Object>> executeQuery(String sql, Object... params) {
        try (PreparedStatement ps = connection.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData md = rs.getMetaData();
                List<Map<String, Object>> rows = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        row.put(md.getColumnLabel(i), rs.getObject(i));
                    }
                    rows.add(row);
                }
                return rows;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Database query failed", e);
        }
    }

    public int executeUpdate(String sql, Object... params) {
        try (PreparedStatement ps = connection.getConnection().prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Database update failed", e);
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) {
            return;
        }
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
}
