package optima.model;

import java.time.LocalDateTime;

public class BackupCatalog {
    private String backupId;
    private String fileName;
    private String location;
    private LocalDateTime createdAt = LocalDateTime.now();
    private long fileSize;
    private String checksum;
    private String verificationStatus = "PENDING";
    private String description;
    private UserAccount createdBy;

    public BackupCatalog(String fileName, long size, String checksum, UserAccount by) {
        this.backupId = "BKP-" + java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(createdAt);
        this.fileName = fileName;
        this.fileSize = size;
        this.checksum = checksum;
        this.createdBy = by;
    }

    public void markVerified(String checksum) {
        this.checksum = checksum;
        this.verificationStatus = "VERIFIED";
    }

    public void markCorrupt() {
        this.verificationStatus = "CORRUPT";
    }

    public void markFailed() {
        this.verificationStatus = "FAILED";
    }

    public String getBackupId() { return backupId; } public void setBackupId(String v) { this.backupId = v; }
    public String getFileName() { return fileName; } public void setFileName(String v) { this.fileName = v; }
    public String getLocation() { return location; } public void setLocation(String v) { this.location = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public long getFileSize() { return fileSize; } public void setFileSize(long v) { this.fileSize = v; }
    public String getChecksum() { return checksum; } public void setChecksum(String v) { this.checksum = v; }
    public String getVerificationStatus() { return verificationStatus; } public void setVerificationStatus(String v) { this.verificationStatus = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
    public UserAccount getCreatedBy() { return createdBy; } public void setCreatedBy(UserAccount v) { this.createdBy = v; }
}
