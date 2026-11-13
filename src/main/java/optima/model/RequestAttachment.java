package optima.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class RequestAttachment {
    private String attachmentId;
    private String fileName;
    private String fileType;
    private long fileSize;
    private String storageReference;
    private LocalDateTime uploadedAt = LocalDateTime.now();

    public RequestAttachment(String fileName, String fileType, long fileSize) {
        this.attachmentId = "ATT-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        this.fileName = fileName;
        this.fileType = fileType;
        this.fileSize = fileSize;
    }

    @Override
    public String toString() {
        return fileName + " (" + Math.max(1, fileSize / 1024) + " KB)";
    }

    public String getAttachmentId() { return attachmentId; } public void setAttachmentId(String v) { this.attachmentId = v; }
    public String getFileName() { return fileName; } public void setFileName(String v) { this.fileName = v; }
    public String getFileType() { return fileType; } public void setFileType(String v) { this.fileType = v; }
    public long getFileSize() { return fileSize; } public void setFileSize(long v) { this.fileSize = v; }
    public String getStorageReference() { return storageReference; } public void setStorageReference(String v) { this.storageReference = v; }
    public LocalDateTime getUploadedAt() { return uploadedAt; } public void setUploadedAt(LocalDateTime v) { this.uploadedAt = v; }
}
