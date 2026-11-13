package optima.dao;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** First-run helper: tests the Supabase connection and creates the Optima tables when they are missing. */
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

    /** True when the Optima tables exist in the connected database. */
    public boolean isSchemaInstalled() {
        try (Statement st = db.getConnection().createStatement();
             ResultSet rs = st.executeQuery("select count(*) from information_schema.tables "
                     + "where table_schema = current_schema() "
                     + "and table_name in ('user_account', 'employee', 'system_config')")) {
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
                st.execute(script);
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
                }
            } catch (SQLException ignored) {
                // nothing more to restore
            }
        }
    }

    /** Turns the common connection failures into a sentence that says what to fix. */
    public static String explain(SQLException e) {
        String m = String.valueOf(e.getMessage());
        String lower = m.toLowerCase();
        Throwable root = e;
        while (root.getCause() != null) {
            root = root.getCause();
        }
        if (lower.contains("not configured")) {
            return m;
        }
        if (root instanceof java.net.UnknownHostException) {
            return "The host name could not be found. Check the host in the connection string (project region) "
                    + "and your internet connection.";
        }
        if (lower.contains("password authentication failed")) {
            return "The database password is wrong. Use the database password of the Supabase project "
                    + "(not your Supabase account password); it can be reset under Project Settings > Database.";
        }
        if (lower.contains("tenant or user not found")) {
            return "Supabase does not know this user. With the pooler the user must be postgres.<project-ref> "
                    + "and the host must be the pooler host of the project's own region.";
        }
        if (root instanceof java.net.SocketTimeoutException || root instanceof java.net.ConnectException
                || lower.contains("connection attempt failed") || lower.contains("timed out")) {
            return "The database did not answer. Use the Session pooler connection string (port 5432), check that the "
                    + "project is not paused in the Supabase dashboard, and check your internet connection.";
        }
        return m;
    }
}
