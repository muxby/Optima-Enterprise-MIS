package optima.adapter;

import java.io.BufferedReader;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;

import optima.dao.DatabaseConnection;

/**
 * GRASP Protected Variations: the Database System adapter for the SQLite backend.
 * It takes the place of the Oracle Data Pump adapter of the design - the controller only knows
 * IDatabaseBackupService. The export is a plain SQL script of the Optima tables written over JDBC.
 */
public class SupabaseBackupAdapter implements IDatabaseBackupService {
    /** Parent tables first, so the script can be replayed without foreign-key errors. */
    private static final String[] TABLES = {
        "branch", "department", "designation", "employee", "employment_history", "attendance",
        "attendance_exception", "role", "permission", "role_permission", "user_account", "audit_log",
        "notification", "system_config", "config_history", "backup_catalog", "asset", "asset_allocation",
        "asset_history", "room", "room_booking", "petty_cash_fund", "petty_cash_transaction", "request",
        "reimbursement_claim", "request_attachment", "request_status_history", "claim_status_history",
        "claim_verification", "stock_item", "stock_movement", "announcement", "announcement_department",
        "announcement_read", "report_definition", "operational_report", "id_sequence"
    };

    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final String directory;
    private long requiredBytes;
    private long availableBytes;
    private String lastError;

    public SupabaseBackupAdapter() {
        this.directory = db.getProperty("backup.dir", "backups");
    }

    public String getDirectory() {
        return directory;
    }

    public long getRequiredBytes() {
        return requiredBytes;
    }

    /** Why the last importSchema() call failed, or null. */
    public String getLastError() {
        return lastError;
    }

    public long getAvailableBytes() {
        return availableBytes;
    }

    /** Compares the free space of the backup folder with the size of the SQLite database. */
    @Override
    public boolean hasSufficientSpace(String location) {
        File dir = new File(location == null || location.isBlank() ? directory : location);
        dir.mkdirs();
        availableBytes = dir.getUsableSpace();
        try (Statement st = db.getConnection().createStatement()) {
            long pages = 0;
            long pageSize = 4096;
            try (ResultSet rs = st.executeQuery("pragma page_count")) {
                if (rs.next()) {
                    pages = rs.getLong(1);
                }
            }
            try (ResultSet rs = st.executeQuery("pragma page_size")) {
                if (rs.next()) {
                    pageSize = rs.getLong(1);
                }
            }
            requiredBytes = Math.max(pages * pageSize * 2, 64 * 1024L);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read the database size: " + e.getMessage(), e);
        }
        return availableBytes > requiredBytes;
    }

    @Override
    public BackupFile exportSchema(String fileName) {
        return exportOptimaSchema(fileName);
    }

    /** UC03 SD operation: exports all Optima tables to a timestamped SQL file. */
    public BackupFile exportOptimaSchema(String timestampedFile) {
        String fileName = timestampedFile;
        File dir = new File(directory);
        dir.mkdirs();
        File file = new File(dir, fileName);
        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8);
             Statement st = db.getConnection().createStatement()) {
            out.print(BackupFile.HEADER + " " + LocalDateTime.now() + "\n");
            for (String table : TABLES) {
                out.print("-- TABLE " + table + "\n");
                try (ResultSet rs = st.executeQuery("select * from " + table)) {
                    ResultSetMetaData md = rs.getMetaData();
                    StringBuilder cols = new StringBuilder();
                    for (int i = 1; i <= md.getColumnCount(); i++) {
                        cols.append(i == 1 ? "" : ", ").append('"').append(md.getColumnName(i)).append('"');
                    }
                    while (rs.next()) {
                        StringBuilder row = new StringBuilder();
                        for (int i = 1; i <= md.getColumnCount(); i++) {
                            row.append(i == 1 ? "" : ", ").append(literal(rs, md, i));
                        }
                        out.print("insert into " + table + " (" + cols + ") values (" + row + ");\n");
                    }
                }
            }
            out.print(BackupFile.TRAILER + "\n");
        } catch (Exception e) {
            throw new IllegalStateException("Database export failed: " + e.getMessage(), e);
        }
        return new BackupFile(fileName, file.length(), file.getAbsolutePath());
    }

    /** One-line SQL literal of a column value. */
    private static String literal(ResultSet rs, ResultSetMetaData md, int i) throws Exception {
        String value = rs.getString(i);
        if (value == null) {
            return "NULL";
        }
        switch (md.getColumnType(i)) {
            case Types.INTEGER:
            case Types.BIGINT:
            case Types.SMALLINT:
            case Types.NUMERIC:
            case Types.DECIMAL:
            case Types.DOUBLE:
            case Types.REAL:
                return value;
            case Types.BOOLEAN:
            case Types.BIT:
                return rs.getBoolean(i) ? "1" : "0";
            default:
                return "'" + value.replace("'", "''").replace("\r", "").replace("\n", "' || char(10) || '") + "'";
        }
    }

    /** Restores a verified backup: empties the Optima tables and replays the script in one transaction. */
    @Override
    public boolean importSchema(BackupFile file) {
        lastError = null;
        if (file == null || !file.verify()) {
            lastError = "The backup file is missing, incomplete or corrupt.";
            return false;
        }
        Connection c = null;
        try {
            c = db.getConnection();
            try (Statement st = c.createStatement()) {
                st.execute("pragma foreign_keys = off");
            }
            c.setAutoCommit(false);
            try (Statement st = c.createStatement();
                 BufferedReader in = Files.newBufferedReader(new File(file.getPath()).toPath(), StandardCharsets.UTF_8)) {
                for (int i = TABLES.length - 1; i >= 0; i--) {
                    st.execute("delete from " + TABLES[i]);
                }
                for (String line = in.readLine(); line != null; line = in.readLine()) {
                    if (!line.isBlank() && !line.startsWith("--")) {
                        st.execute(line);
                    }
                }
            }
            c.commit();
            return true;
        } catch (Exception e) {
            lastError = e.getMessage();
            try {
                if (c != null) {
                    c.rollback();
                }
            } catch (Exception ignored) {
                // the connection is already unusable
            }
            return false;
        } finally {
            try {
                if (c != null) {
                    c.setAutoCommit(true);
                    try (Statement st = c.createStatement()) {
                        st.execute("pragma foreign_keys = on");
                    }
                }
            } catch (Exception ignored) {
                // nothing more to restore
            }
        }
    }
}
