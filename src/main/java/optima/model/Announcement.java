package optima.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import optima.model.enums.AudienceType;
import optima.model.enums.Priority;
import optima.service.ValidationResult;

/** GRASP Information Expert + Creator: validates and publishes itself and creates its read receipts. */
public class Announcement {
    private String announcementId;
    private String title;
    private String message;
    private String category;
    private AudienceType audienceType;
    private Priority priority = Priority.NORMAL;
    private LocalDateTime publishAt;
    private LocalDate expiresAt;
    private String publicationStatus = "DRAFT";
    private boolean isPinned;

    private UserAccount author;
    private Branch targetBranch;
    private List<Department> targetDepartments = new ArrayList<>();
    private final List<AnnouncementRead> reads = new ArrayList<>();

    public Announcement(UserAccount author) {
        this.announcementId = "ANN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.author = author;
    }

    /** Executive announcements default to the whole organisation and Important priority (ext. 1b). */
    public void applyExecutiveDefaults() {
        this.audienceType = AudienceType.ORGANISATION;
        this.priority = Priority.IMPORTANT;
    }

    public void setContent(String title, String message, String category) {
        this.title = title == null ? null : title.trim();
        this.message = message == null ? null : message.trim();
        this.category = category;
    }

    public void setAudience(AudienceType audience) {
        this.audienceType = audience;
    }

    public void setSchedule(Priority priority, LocalDateTime publishAt, LocalDate expiresAt) {
        this.priority = priority;
        this.publishAt = publishAt;
        this.expiresAt = expiresAt;
    }

    public ValidationResult validate() {
        ValidationResult result = new ValidationResult();
        if (title == null || title.isBlank()) {
            result.addError("title", "Title is required.");
        }
        if (message == null || message.isBlank()) {
            result.addError("message", "Message is required.");
        }
        if (audienceType == null) {
            result.addError("audience", "Select an audience.");
        } else if (audienceType == AudienceType.SELECTED_DEPARTMENTS && targetDepartments.isEmpty()) {
            result.addError("audience", "Select at least one department.");
        }
        if (priority == null) {
            result.addError("priority", "Select a priority.");
        }
        if (publishAt == null) {
            result.addError("publishAt", "Publish date and time are required.");
        } else if (expiresAt != null && !expiresAt.isAfter(publishAt.toLocalDate())) {
            result.addError("expiryDate", "Expiry date must be after the publish date.");
        }
        return result;
    }

    /** Published immediately, or scheduled when the publish time is in the future (ext. 5a). */
    public void publish() {
        this.publicationStatus = publishAt.isAfter(LocalDateTime.now()) ? "SCHEDULED" : "PUBLISHED";
        this.isPinned = priority == Priority.IMPORTANT;
    }

    public List<AnnouncementRead> initReadTracking(List<Employee> recipients) {
        reads.clear();
        for (Employee recipient : recipients) {
            AnnouncementRead read = new AnnouncementRead(recipient);
            read.setAnnouncementId(announcementId);
            reads.add(read);
        }
        return reads;
    }

    public String getAnnouncementId() { return announcementId; } public void setAnnouncementId(String v) { this.announcementId = v; }
    public String getTitle() { return title; } public void setTitle(String v) { this.title = v; }
    public String getMessage() { return message; } public void setMessage(String v) { this.message = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public AudienceType getAudienceType() { return audienceType; } public void setAudienceType(AudienceType v) { this.audienceType = v; }
    public Priority getPriority() { return priority; } public void setPriority(Priority v) { this.priority = v; }
    public LocalDateTime getPublishAt() { return publishAt; } public void setPublishAt(LocalDateTime v) { this.publishAt = v; }
    public LocalDate getExpiresAt() { return expiresAt; } public void setExpiresAt(LocalDate v) { this.expiresAt = v; }
    public String getPublicationStatus() { return publicationStatus; } public void setPublicationStatus(String v) { this.publicationStatus = v; }
    public boolean isPinned() { return isPinned; } public void setPinned(boolean v) { this.isPinned = v; }
    public UserAccount getAuthor() { return author; } public void setAuthor(UserAccount v) { this.author = v; }
    public Branch getTargetBranch() { return targetBranch; } public void setTargetBranch(Branch v) { this.targetBranch = v; }
    public List<Department> getTargetDepartments() { return targetDepartments; } public void setTargetDepartments(List<Department> v) { this.targetDepartments = v; }
    public List<AnnouncementRead> getReads() { return reads; }
}
