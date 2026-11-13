package optima.service;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Year;

import optima.dao.DataAccessException;
import optima.dao.DatabaseConnection;

/** GRASP Pure Fabrication: issues business numbers such as EMP-2026-0001 from the id_sequence table. */
public class SequenceGenerator {
    private final DatabaseConnection connection = DatabaseConnection.getInstance();

    public String nextId(String prefix) {
        int year = Year.now().getValue();
        String sql = "insert into id_sequence (prefix, year, last_value) values (?, ?, 1) "
                + "on conflict (prefix, year) do update set last_value = id_sequence.last_value + 1 "
                + "returning last_value";
        try (PreparedStatement ps = connection.getConnection().prepareStatement(sql)) {
            ps.setString(1, prefix);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return String.format("%s-%d-%04d", prefix, year, rs.getInt(1));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not generate the next " + prefix + " number", e);
        }
    }
}
