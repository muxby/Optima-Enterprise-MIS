package optima.dao;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** First-run helper: tests the SQLite connection and creates the Optima tables when they are missing. */
public final class DatabaseSetup {
    private final DatabaseConnection db = DatabaseConnection.getInstance();

    /** Opens a connection with the current settings; throws with a readable explanation when it fails. */
    public void testConnection() {
        try (Statement st = db.getConnection().createStatement(); ResultSet rs = st.executeQuery("select 1")) {
            rs.next();
        } catch (SQLException e) {
            db.close();
            throw new DataAccessException(explain(e));
        }
    }

    /** True when the Optima tables exist in the connected SQLite database. */
    public boolean isSchemaInstalled() {
        try (Statement st = db.getConnection().createStatement();
             ResultSet rs = st.executeQuery("select count(*) from sqlite_master "
                     + "where type = 'table' and name in ('user_account', 'employee', 'system_config')")) {
            rs.next();
            return rs.getInt(1) == 3;
        } catch (SQLException e) {
            throw new DataAccessException(explain(e));
        }
    }

    /** Runs the bundled schema.sql (tables, security settings and sample data) in one transaction. */
    public void installSchema() {
        String script;
        try (InputStream in = DatabaseSetup.class.getResourceAsStream("/optima/schema.sql")) {
            if (in == null) {
                throw new DataAccessException("schema.sql is not bundled with the application.");
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new DataAccessException("Could not read schema.sql", e);
        }
        Connection c = null;
        try {
            c = db.getConnection();
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                for (String stmt : splitSqlStatements(script)) {
                    st.execute(stmt);
                }
            }
            c.commit();
        } catch (SQLException e) {
            try {
                if (c != null) {
                    c.rollback();
                }
            } catch (SQLException ignored) {
                // connection already unusable
            }
            throw new DataAccessException("Creating the tables failed: " + e.getMessage());
        } finally {
            try {
                if (c != null) {
                    c.setAutoCommit(true);
                    try (Statement st = c.createStatement()) {
                        st.execute("pragma foreign_keys = on");
                    }
                }
            } catch (SQLException ignored) {
                // nothing more to restore
            }
        }
    }

    /** Splits a SQL script into individual statements, ignoring semicolons inside quotes or comments. */
    private static List<String> splitSqlStatements(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inLineComment = false;
        for (int i = 0; i < script.length(); i++) {
            char ch = script.charAt(i);
            char next = i + 1 < script.length() ? script.charAt(i + 1) : '\0';
            if (inLineComment) {
                if (ch == '\n') {
                    inLineComment = false;
                    current.append(ch);
                }
                continue;
            }
            if (!inSingleQuote && ch == '-' && next == '-') {
                inLineComment = true;
                i++;
                continue;
            }
            if (ch == '\'') {
                if (inSingleQuote && next == '\'') {
                    current.append("''");
                    i++;
                    continue;
                }
                inSingleQuote = !inSingleQuote;
                current.append(ch);
                continue;
            }
            if (!inSingleQuote && ch == ';') {
                String s = current.toString().trim();
                if (!s.isEmpty()) {
                    statements.add(s);
                }
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            statements.add(tail);
        }
        return statements;
    }

    /** Turns the common SQLite connection failures into a readable message. */
    public static String explain(SQLException e) {
        String m = String.valueOf(e.getMessage());
        String lower = m.toLowerCase();
        if (lower.contains("not configured")) {
            return m;
        }
        if (lower.contains("sqlite_busy") || lower.contains("database is locked")) {
            return "The SQLite database file is currently locked by another process. Close any other instance and try again.";
        }
        if (lower.contains("readonly") || lower.contains("permission denied")) {
            return "Optima cannot write to the SQLite database file. Choose a writable folder for db.url.";
        }
        return m;
    }
}
