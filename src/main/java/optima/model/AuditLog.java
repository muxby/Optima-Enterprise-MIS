package optima.model;

import java.time.LocalDateTime;

/** Created only by the AuditLogger service. */
public class AuditLog {
    private long auditId;
    private String action;
    private String entityType;
    private String entityId;
    private LocalDateTime timestamp = LocalDateTime.now();
    private String details;
    private String sourceModule;
    private UserAccount actor;

    public AuditLog(UserAccount actor, String action, String entityType, String entityId) {
        this.actor = actor;
        this.action = action;
        this.entityType = entityType;
        this.entityId = entityId;
        this.sourceModule = entityType;
    }

    public long getAuditId() { return auditId; } public void setAuditId(long v) { this.auditId = v; }
    public String getAction() { return action; } public void setAction(String v) { this.action = v; }
    public String getEntityType() { return entityType; } public void setEntityType(String v) { this.entityType = v; }
    public String getEntityId() { return entityId; } public void setEntityId(String v) { this.entityId = v; }
    public LocalDateTime getTimestamp() { return timestamp; } public void setTimestamp(LocalDateTime v) { this.timestamp = v; }
    public String getDetails() { return details; } public void setDetails(String v) { this.details = v; }
    public String getSourceModule() { return sourceModule; } public void setSourceModule(String v) { this.sourceModule = v; }
    public UserAccount getActor() { return actor; } public void setActor(UserAccount v) { this.actor = v; }
}
