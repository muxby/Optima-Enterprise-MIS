package optima.service;

import optima.dao.AuditLogDAO;
import optima.model.AuditLog;
import optima.model.UserAccount;

/** GRASP Pure Fabrication + Singleton: writes AuditLog entries for every controller. */
public final class AuditLogger {
    private static AuditLogger instance;
    private final AuditLogDAO auditDAO = new AuditLogDAO();

    private AuditLogger() {
    }

    public static synchronized AuditLogger getInstance() {
        if (instance == null) {
            instance = new AuditLogger();
        }
        return instance;
    }

    public void record(UserAccount actor, String action, String entityType, String entityId) {
        auditDAO.save(new AuditLog(actor, action, entityType, entityId));
    }

    public void record(UserAccount actor, String action, String entityType, String entityId, String details) {
        AuditLog entry = new AuditLog(actor, action, entityType, entityId);
        entry.setDetails(details);
        auditDAO.save(entry);
    }
}
