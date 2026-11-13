package optima.dao;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Singleton holding the one JDBC connection of the desktop client to the Supabase PostgreSQL
 * database. Settings come from config.properties in the working directory (db.url, db.user,
 * db.password); the environment variables OPTIMA_DB_URL / OPTIMA_DB_USER / OPTIMA_DB_PASSWORD
 * override the file.
 */
public final class DatabaseConnection {
    private static final long VALIDATE_AFTER_IDLE_MS = 60_000;
    private static DatabaseConnection instance;

    private final Properties props = new Properties();
    private String url;
    private String user;
    private String password;
    private Connection connection;
    private long lastUsed;

    private DatabaseConnection() {
        File file = new File("config.properties");
        try (InputStream in = file.isFile() ? new FileInputStream(file)
                : DatabaseConnection.class.getResourceAsStream("/config.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (Exception e) {
            throw new DataAccessException("Could not read config.properties", e);
        }
        url = setting("OPTIMA_DB_URL", "db.url");
        user = setting("OPTIMA_DB_USER", "db.user");
        password = setting("OPTIMA_DB_PASSWORD", "db.password");
        normaliseUrl();
    }

    private String setting(String env, String key) {
        String value = System.getenv(env);
        return (value == null || value.isBlank() ? props.getProperty(key, "") : value).trim();
    }

    /** Accepts a JDBC URL or the "postgresql://user:password@host:port/db" URI shown by Supabase. */
    private void normaliseUrl() {
        if (url.startsWith("postgresql://") || url.startsWith("postgres://")) {
            String rest = url.substring(url.indexOf("//") + 2);
            int at = rest.lastIndexOf('@');
            if (at > 0) {
                String credentials = rest.substring(0, at);
                rest = rest.substring(at + 1);
                int colon = credentials.indexOf(':');
                if (user.isEmpty()) {
                    user = colon < 0 ? credentials : credentials.substring(0, colon);
                }
                if (password.isEmpty() && colon >= 0) {
                    password = credentials.substring(colon + 1);
                }
            }
            url = "jdbc:postgresql://" + rest;
        }
        if (url.startsWith("jdbc:postgresql:") && !url.contains("sslmode=")) {
            url += (url.contains("?") ? "&" : "?") + "sslmode=require";
        }
    }

    public static synchronized DatabaseConnection getInstance() {
        if (instance == null) {
            instance = new DatabaseConnection();
        }
        return instance;
    }

    public boolean isConfigured() {
        return url.startsWith("jdbc:postgresql:") && !url.contains("YOUR-") && !user.isEmpty()
                && !password.isEmpty() && !password.contains("YOUR-");
    }

    public synchronized Connection getConnection() throws SQLException {
        long now = System.currentTimeMillis();
        boolean stale = connection == null || connection.isClosed()
                || (now - lastUsed > VALIDATE_AFTER_IDLE_MS && connection.getAutoCommit() && !connection.isValid(5));
        if (stale) {
            if (!isConfigured()) {
                throw new SQLException("The database is not configured. Put your Supabase connection details "
                        + "(db.url, db.user, db.password) in config.properties next to the application.");
            }
            closeQuietly();
            DriverManager.setLoginTimeout(20);
            Properties login = new Properties();
            login.setProperty("user", user);
            login.setProperty("password", password);
            login.setProperty("ApplicationName", "Optima");
            connection = DriverManager.getConnection(url, login);
        }
        lastUsed = now;
        return connection;
    }

    /** Replaces the connection settings (used by the connection set-up screen) and drops the open connection. */
    public synchronized void configure(String urlOrUri, String user, String password) {
        closeQuietly();
        this.url = urlOrUri == null ? "" : urlOrUri.trim();
        this.user = user == null ? "" : user.trim();
        this.password = password == null ? "" : password;
        normaliseUrl();
    }

    /** Writes the current settings to config.properties in the working directory. */
    public synchronized void save() throws java.io.IOException {
        Properties out = new Properties();
        out.setProperty("db.url", url);
        out.setProperty("db.user", user);
        out.setProperty("db.password", password);
        out.setProperty("print.printer", props.getProperty("print.printer", ""));
        out.setProperty("files.dir", props.getProperty("files.dir", "optima-files"));
        out.setProperty("backup.dir", props.getProperty("backup.dir", "backups"));
        try (java.io.Writer w = java.nio.file.Files.newBufferedWriter(new File("config.properties").toPath())) {
            out.store(w, "Optima - Supabase connection (written by the connection set-up screen)");
        }
    }

    public String getUrl() {
        return url;
    }

    public String getUser() {
        return user;
    }

    public String getProperty(String key, String defaultValue) {
        return props.getProperty(key, defaultValue);
    }

    public synchronized void close() {
        closeQuietly();
    }

    private void closeQuietly() {
        try {
            if (connection != null) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // closing a broken connection
        }
        connection = null;
    }
}
