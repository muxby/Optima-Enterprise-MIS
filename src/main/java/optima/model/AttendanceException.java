package optima.model;

import java.time.LocalDateTime;

public class AttendanceException {
    private long exceptionId;
    private String exceptionType;
    private LocalDateTime detectedAt = LocalDateTime.now();
    private String resolutionStatus = "Open";
    private String resolutionReason;
    private UserAccount resolvedBy;

    public AttendanceException(String exceptionType) {
        this.exceptionType = exceptionType;
    }

    public void resolve(String status, String reason, UserAccount by) {
        this.resolutionStatus = status;
        this.resolutionReason = reason;
        this.resolvedBy = by;
    }

    public long getExceptionId() { return exceptionId; } public void setExceptionId(long v) { this.exceptionId = v; }
    public String getExceptionType() { return exceptionType; } public void setExceptionType(String v) { this.exceptionType = v; }
    public LocalDateTime getDetectedAt() { return detectedAt; } public void setDetectedAt(LocalDateTime v) { this.detectedAt = v; }
    public String getResolutionStatus() { return resolutionStatus; } public void setResolutionStatus(String v) { this.resolutionStatus = v; }
    public String getResolutionReason() { return resolutionReason; } public void setResolutionReason(String v) { this.resolutionReason = v; }
    public UserAccount getResolvedBy() { return resolvedBy; } public void setResolvedBy(UserAccount v) { this.resolvedBy = v; }
}
