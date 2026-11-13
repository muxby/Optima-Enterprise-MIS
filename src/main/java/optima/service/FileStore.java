package optima.service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import optima.dao.DatabaseConnection;

/** Pure Fabrication: keeps a copy of uploaded attachments and receipts in the application's file folder. */
public final class FileStore {
    private FileStore() {
    }

    public static File directory(String name) {
        File dir = new File(DatabaseConnection.getInstance().getProperty("files.dir", "optima-files"), name);
        dir.mkdirs();
        return dir;
    }

    /** Copies the file into the attachments folder and returns the stored path. */
    public static String store(File source, String attachmentId) {
        try {
            File target = new File(directory("attachments"), attachmentId + "_" + source.getName());
            Files.copy(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return target.getAbsolutePath();
        } catch (Exception e) {
            throw new IllegalStateException("Could not store the attachment " + source.getName() + ": " + e.getMessage(), e);
        }
    }
}
