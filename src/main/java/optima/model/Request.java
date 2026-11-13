package optima.model;

import java.io.File;
import java.time.Duration;
import java.time.LocalDateTime;

import optima.model.enums.Priority;
import optima.model.enums.RequestStatus;

/** A complaint or service request raised through the self-service portal (UC-07 / UC-08). */
public class Request extends WorkflowRequest {
    private String requestType;
    private String category;
    private String subject;
    private String description;
    private String location;
    private Priority priority = Priority.MEDIUM;
    private boolean isConfidential;
    private boolean isDraft;
    private Duration targetResponseTime;
    private Duration resolutionDuration;
    private String resolutionRemarks;
    private Integer rating;
    private UserAccount assignedManager;

    public Request(String ticketNumber, String details, Department departmentTag) {
        this.number = ticketNumber;
        this.description = details;
        this.department = departmentTag;
    }

    public RequestAttachment addAttachment(File file) {
        return attach(file);
    }

    /** Overdue when it is still open and the target response time has passed. */
    public boolean isOverdue() {
        return isOpen() && submittedAt != null && targetResponseTime != null
                && LocalDateTime.now().isAfter(submittedAt.plus(targetResponseTime));
    }

    public void recordResolution(String remarks) {
        this.resolutionRemarks = remarks;
        this.resolutionDuration = calculateResolutionDuration();
    }

    private Duration calculateResolutionDuration() {
        if (submittedAt == null) {
            return Duration.ZERO;
        }
        return Duration.between(submittedAt, closedAt == null ? LocalDateTime.now() : closedAt);
    }

    public void rate(int rating) {
        if (status != RequestStatus.RESOLVED) {
            throw new IllegalStateException("Only a resolved request can be rated.");
        }
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5.");
        }
        this.rating = rating;
    }

    @Override
    protected StatusHistoryEntry createHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by,
                                               String remarks) {
        if (newStatus == RequestStatus.IN_REVIEW) {
            this.assignedManager = by;
        }
        return new RequestStatusHistory(oldStatus, newStatus, by);
    }

    public String getTicketNumber() {
        return number;
    }

    public String getRequestType() { return requestType; } public void setRequestType(String v) { this.requestType = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public String getSubject() { return subject; } public void setSubject(String v) { this.subject = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
    public String getLocation() { return location; } public void setLocation(String v) { this.location = v; }
    public Priority getPriority() { return priority; } public void setPriority(Priority v) { this.priority = v; }
    public boolean isConfidential() { return isConfidential; } public void setConfidential(boolean v) { this.isConfidential = v; }
    public boolean isDraft() { return isDraft; } public void setDraft(boolean v) { this.isDraft = v; }
    public Duration getTargetResponseTime() { return targetResponseTime; } public void setTargetResponseTime(Duration v) { this.targetResponseTime = v; }
    public Duration getResolutionDuration() { return resolutionDuration; } public void setResolutionDuration(Duration v) { this.resolutionDuration = v; }
    public String getResolutionRemarks() { return resolutionRemarks; } public void setResolutionRemarks(String v) { this.resolutionRemarks = v; }
    public Integer getRating() { return rating; } public void setRating(Integer v) { this.rating = v; }
    public UserAccount getAssignedManager() { return assignedManager; } public void setAssignedManager(UserAccount v) { this.assignedManager = v; }
}
