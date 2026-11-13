package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.BackupCatalog;

public class BackupCatalogDAO extends JdbcRepository<BackupCatalog, String> {
    public BackupCatalogDAO() {
        super("backup_catalog", "backup_id");
    }

    @Override
    protected BackupCatalog mapRow(ResultSet rs) throws SQLException {
        BackupCatalog b = new BackupCatalog(rs.getString("file_name"), rs.getLong("file_size"),
                rs.getString("checksum"), userRef(rs.getString("created_by")));
        b.setBackupId(rs.getString("backup_id"));
        b.setLocation(rs.getString("location"));
        b.setCreatedAt(dateTime(rs, "created_at"));
        b.setVerificationStatus(rs.getString("verification_status"));
        b.setDescription(rs.getString("description"));
        return b;
    }

    public List<BackupCatalog> findAllOrderByDate() {
        return query(baseSelect() + " order by t.created_at desc", this::mapRow);
    }

    public BackupCatalog findLastSuccessful() {
        return queryOne(baseSelect() + " where t.verification_status = 'VERIFIED' order by t.created_at desc limit 1",
                this::mapRow);
    }

    @Override
    public void save(BackupCatalog b) {
        execute("insert into backup_catalog (backup_id, file_name, location, created_at, file_size, checksum, "
                + "verification_status, description, created_by) values (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                b.getBackupId(), b.getFileName(), b.getLocation(), b.getCreatedAt(), b.getFileSize(), b.getChecksum(),
                b.getVerificationStatus(), b.getDescription(), username(b.getCreatedBy()));
    }
}
