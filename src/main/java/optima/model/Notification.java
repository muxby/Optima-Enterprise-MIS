package optima.model;

import java.time.LocalDateTime;

/** In-app notification; created only by the notification service. */
public class Notification {
    private long notificationId;
    private String message;
    private String reference;
    private LocalDateTime createdAt = LocalDateTime.now();
    private boolean isRead;
    private UserAccount recipient;

    public Notification(UserAccount recipient, String message, String reference) {
        this.recipient = recipient;
        this.message = message;
        this.reference = reference;
    }

    public void markRead() {
        this.isRead = true;
    }

    public long getNotificationId() { return notificationId; } public void setNotificationId(long v) { this.notificationId = v; }
    public String getMessage() { return message; } public void setMessage(String v) { this.message = v; }
    public String getReference() { return reference; } public void setReference(String v) { this.reference = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public boolean isRead() { return isRead; } public void setRead(boolean v) { this.isRead = v; }
    public UserAccount getRecipient() { return recipient; } public void setRecipient(UserAccount v) { this.recipient = v; }
}
