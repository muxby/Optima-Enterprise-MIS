package optima.adapter;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;

import optima.model.BackupCatalog;
import optima.model.UserAccount;

/** GRASP Information Expert + Creator: verifies its own header and checksum and creates its catalogue entry. */
public class BackupFile {
    public static final String HEADER = "-- OPTIMA BACKUP";
    public static final String TRAILER = "-- END OF OPTIMA BACKUP";

    private final String fileName;
    private final String path;
    private final long sizeBytes;
    private String checksum;

    public BackupFile(String fileName, long size, String path) {
        this.fileName = fileName;
        this.sizeBytes = size;
        this.path = path;
    }

    /** Verified when the file is complete (header, trailer, expected size) and a checksum can be computed. */
    public boolean verify() {
        File file = new File(path);
        if (!file.isFile() || file.length() == 0 || file.length() != sizeBytes) {
            return false;
        }
        try (BufferedReader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            String first = in.readLine();
            String last = first;
            for (String line = first; line != null; line = in.readLine()) {
                if (!line.isBlank()) {
                    last = line;
                }
            }
            if (first == null || !first.startsWith(HEADER) || !last.startsWith(TRAILER)) {
                return false;
            }
            checksum = computeChecksum();
            return checksum != null;
        } catch (Exception e) {
            return false;
        }
    }

    private String computeChecksum() {
        try (InputStream in = Files.newInputStream(new File(path).toPath())) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
                digest.update(buffer, 0, n);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public BackupCatalog createCatalogEntry(String description, UserAccount admin) {
        BackupCatalog entry = new BackupCatalog(fileName, sizeBytes, checksum, admin);
        entry.setDescription(description);
        entry.setLocation(path);
        return entry;
    }

    public String getFileName() { return fileName; }
    public String getPath() { return path; }
    public long getSizeBytes() { return sizeBytes; }
    public String getChecksum() { return checksum; } public void setChecksum(String v) { this.checksum = v; }
}
