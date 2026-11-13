package optima.adapter;

/** GRASP Indirection: isolates Optima from the Database System used for backups. */
public interface IDatabaseBackupService {
    boolean hasSufficientSpace(String location);

    BackupFile exportSchema(String fileName);

    boolean importSchema(BackupFile file);
}
