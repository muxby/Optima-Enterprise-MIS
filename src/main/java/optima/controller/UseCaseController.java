package optima.controller;

import optima.dao.PersistenceHandler;
import optima.model.Employee;
import optima.model.UserAccount;
import optima.service.AuditLogger;
import optima.service.INotificationService;
import optima.service.InAppNotificationService;
import optima.service.TransactionManager;
import optima.service.ValidationResult;

/**
 * GRASP Controller: base of the use-case controllers. Holds the collaborators every controller
 * shares (current user, audit, transactions, notifications) - High Cohesion, Low Coupling.
 */
public abstract class UseCaseController {
    protected UserAccount currentUser;
    protected AuditLogger audit;
    protected TransactionManager tx;
    protected INotificationService notifier;
    protected PersistenceHandler persistence;
    private String lastMessage;

    protected UseCaseController(UserAccount currentUser) {
        this.currentUser = currentUser;
        this.audit = AuditLogger.getInstance();
        this.tx = new TransactionManager();
        this.notifier = new InAppNotificationService();
        this.persistence = new PersistenceHandler();
    }

    protected boolean checkPermission(String module, String action) {
        return currentUser != null && currentUser.getRole() != null && currentUser.getRole().grants(module, action);
    }

    /** Stops the operation when the signed-in user's role does not grant the action. */
    protected void requirePermission(String module, String action) {
        if (!checkPermission(module, action)) {
            throw new SecurityException("Your role is not permitted to " + action.toLowerCase() + " in this module.");
        }
    }

    protected void flagInvalidFields(ValidationResult result) {
        lastMessage = result.toString();
    }

    protected void reportNotFound() {
        lastMessage = "No matching record was found.";
    }

    protected void report(String message) {
        lastMessage = message;
    }

    /** The message of the last flagInvalidFields() / reportNotFound() call. */
    public String getLastMessage() {
        return lastMessage;
    }

    /** Self-service operations need the account to be linked to an employee record. */
    protected Employee requireEmployee() {
        if (currentUser.getEmployee() == null) {
            throw new IllegalStateException("Your account is not linked to an employee record.");
        }
        return currentUser.getEmployee();
    }

    protected static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
