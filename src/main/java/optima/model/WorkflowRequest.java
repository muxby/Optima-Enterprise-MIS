package optima.model;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import optima.model.enums.RequestStatus;

/**
 * GRASP Polymorphism (Template Method) + Information Expert: changeStatus() enforces the
 * workflow and calls the abstract createHistory() of Request / ReimbursementClaim.
 */
public abstract class WorkflowRequest {
    protected String number;
    protected RequestStatus status;
    protected LocalDateTime submittedAt;
    protected LocalDateTime closedAt;
    protected int version;

    protected Employee requester;
    protected Department department;
    protected WorkflowRequest referencedItem;
    protected final List<StatusHistoryEntry> history = new ArrayList<>();
    protected final List<RequestAttachment> attachments = new ArrayList<>();

    public StatusHistoryEntry changeStatus(RequestStatus newStatus, UserAccount by, String remarks) {
        if (!canTransitionTo(newStatus)) {
            throw new IllegalStateException("A " + status + " item cannot be moved to " + newStatus + ".");
        }
        RequestStatus old = status;
        status = newStatus;
        LocalDateTime now = LocalDateTime.now();
        if (newStatus == RequestStatus.PENDING && submittedAt == null) {
            submittedAt = now;
        }
        if (newStatus == RequestStatus.RESOLVED || newStatus == RequestStatus.REJECTED) {
            closedAt = now;
        }
        StatusHistoryEntry entry = createHistory(old, newStatus, by, remarks);
        entry.setItemNumber(number);
        entry.setRemarks(remarks);
        history.add(entry);
        return entry;
    }

    public boolean canTransitionTo(RequestStatus s) {
        return getAllowedTransitions().contains(s);
    }

    public List<RequestStatus> getAllowedTransitions() {
        if (status == null) {
            return List.of(RequestStatus.PENDING);
        }
        switch (status) {
            case PENDING:
                return List.of(RequestStatus.IN_REVIEW, RequestStatus.REJECTED);
            case IN_REVIEW:
                return List.of(RequestStatus.RESOLVED, RequestStatus.REJECTED);
            default:
                return List.of();
        }
    }

    public List<StatusHistoryEntry> getStatusTimeline() {
        return history;
    }

    protected RequestAttachment attach(File file) {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        RequestAttachment att = new RequestAttachment(name, dot < 0 ? "" : name.substring(dot + 1).toLowerCase(), file.length());
        att.setStorageReference(file.getAbsolutePath());
        attachments.add(att);
        return att;
    }

    public boolean isOpen() {
        return status == RequestStatus.PENDING || status == RequestStatus.IN_REVIEW;
    }

    /** The most recent history entry (the one created by the last status change). */
    public StatusHistoryEntry getLatestHistory() {
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    protected abstract StatusHistoryEntry createHistory(RequestStatus oldStatus, RequestStatus newStatus,
                                                        UserAccount by, String remarks);

    public String getNumber() { return number; } public void setNumber(String v) { this.number = v; }
    public RequestStatus getStatus() { return status; } public void setStatus(RequestStatus v) { this.status = v; }
    public LocalDateTime getSubmittedAt() { return submittedAt; } public void setSubmittedAt(LocalDateTime v) { this.submittedAt = v; }
    public LocalDateTime getClosedAt() { return closedAt; } public void setClosedAt(LocalDateTime v) { this.closedAt = v; }
    public int getVersion() { return version; } public void setVersion(int v) { this.version = v; }
    public Employee getRequester() { return requester; } public void setRequester(Employee v) { this.requester = v; }
    public Department getDepartment() { return department; } public void setDepartment(Department v) { this.department = v; }
    public WorkflowRequest getReferencedItem() { return referencedItem; } public void setReferencedItem(WorkflowRequest v) { this.referencedItem = v; }
    public List<StatusHistoryEntry> getHistory() { return history; }
    public List<RequestAttachment> getAttachments() { return attachments; }
}
