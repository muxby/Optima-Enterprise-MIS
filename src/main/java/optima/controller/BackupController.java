package optima.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.adapter.BackupFile;
import optima.adapter.IDatabaseBackupService;
import optima.adapter.SupabaseBackupAdapter;
import optima.dao.BackupCatalogDAO;
import optima.model.BackupCatalog;
import optima.model.UserAccount;
import optima.service.OperationResult;

/** GRASP Controller for UC-03 Maintain Data Backup. */
public class BackupController extends UseCaseController {
    private final BackupCatalogDAO catalogDAO = new BackupCatalogDAO();
    private final IDatabaseBackupService backupSvc;
    private final String location;
    private BackupCatalog lastSuccessful;

    public BackupController(UserAccount currentUser) {
        super(currentUser);
        SupabaseBackupAdapter adapter = new SupabaseBackupAdapter();
        this.backupSvc = adapter;
        this.location = adapter.getDirectory();
    }

    public List<BackupCatalog> openBackupRestore() {
        requirePermission(Modules.BACKUP, Modules.VIEW);
        List<BackupCatalog> entries = catalogDAO.findAllOrderByDate();
        lastSuccessful = catalogDAO.findLastSuccessful();
        return entries;
    }

    public BackupCatalog getLastSuccessful() {
        return lastSuccessful;
    }

    public String getLocation() {
        return new java.io.File(location).getAbsolutePath();
    }

    public OperationResult createBackup(String description) {
        requirePermission(Modules.BACKUP, Modules.CREATE);
        boolean spaceOk = backupSvc.hasSufficientSpace(location);
        if (!spaceOk) {
            SupabaseBackupAdapter a = (SupabaseBackupAdapter) backupSvc;
            reportSpace(a.getRequiredBytes(), a.getAvailableBytes());
            return OperationResult.fail(getLastMessage());
        }
        String fileName = "optima_backup_" + DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now()) + ".sql";
        BackupFile file;
        try {
            file = backupSvc.exportSchema(fileName);
        } catch (RuntimeException e) {
            BackupCatalog failed = new BackupCatalog(fileName, 0, null, currentUser);
            failed.setDescription(description);
            failed.setLocation(location);
            failed.markFailed();
            catalogDAO.save(failed);
            audit.record(currentUser, "BACKUP_FAILED", "BackupCatalog", fileName, e.getMessage());
            return OperationResult.fail(e.getMessage());
        }
        boolean verified = file.verify();
        BackupCatalog entry = file.createCatalogEntry(description, currentUser);
        if (verified) {
            entry.markVerified(file.getChecksum());
        } else {
            entry.markCorrupt();
        }
        catalogDAO.save(entry);
        audit.record(currentUser, "BACKUP", "BackupCatalog", fileName);
        Map<String, Object> data = new HashMap<>();
        data.put("fileName", fileName);
        data.put("size", file.getSizeBytes());
        data.put("verified", verified);
        data.put("path", file.getPath());
        return verified ? OperationResult.ok(fileName, data)
                : OperationResult.fail("The backup file " + fileName + " failed verification and was catalogued as CORRUPT.");
    }

    /**
     * Restores the database from a verified backup of the catalogue. Everything recorded after
     * that backup is replaced by the backup's contents.
     */
    public OperationResult restoreBackup(String backupId) {
        requirePermission(Modules.BACKUP, Modules.CREATE);
        BackupCatalog entry = catalogDAO.findById(backupId);
        if (entry == null) {
            reportNotFound();
            return OperationResult.fail(getLastMessage());
        }
        if (!"VERIFIED".equals(entry.getVerificationStatus())) {
            return OperationResult.fail("Only a verified backup can be restored.");
        }
        java.io.File stored = new java.io.File(String.valueOf(entry.getLocation()));
        if (!stored.isFile()) {
            return OperationResult.fail("The backup file is not on this computer: " + entry.getLocation());
        }
        BackupFile file = new BackupFile(entry.getFileName(), stored.length(), stored.getPath());
        if (!file.verify() || !file.getChecksum().equals(entry.getChecksum())) {
            return OperationResult.fail("The backup file has changed since it was created (checksum mismatch).");
        }
        if (!backupSvc.importSchema(file)) {
            return OperationResult.fail("The restore failed and nothing was changed: "
                    + ((SupabaseBackupAdapter) backupSvc).getLastError());
        }
        optima.service.ConfigurationManager.getInstance().reload();
        audit.record(currentUser, "RESTORE", "BackupCatalog", entry.getFileName());
        return OperationResult.ok(entry.getFileName(), null);
    }

    private void reportSpace(long required, long available) {
        report(String.format("Not enough disk space for the backup: about %,d KB needed, %,d KB available in %s.",
                required / 1024, available / 1024, getLocation()));
    }
}
