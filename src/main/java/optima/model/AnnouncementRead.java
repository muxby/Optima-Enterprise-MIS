package optima.model;

import java.time.LocalDateTime;

/** Read receipt: created unread for each targeted employee; readAt is set when it is opened. */
public class AnnouncementRead {
    private long readReceiptId;
    private String announcementId;
    private LocalDateTime readAt;
    private Employee recipient;

    public AnnouncementRead(Employee recipient) {
        this.recipient = recipient;
    }

    public void markRead() {
        this.readAt = LocalDateTime.now();
    }

    public long getReadReceiptId() { return readReceiptId; } public void setReadReceiptId(long v) { this.readReceiptId = v; }
    public String getAnnouncementId() { return announcementId; } public void setAnnouncementId(String v) { this.announcementId = v; }
    public LocalDateTime getReadAt() { return readAt; } public void setReadAt(LocalDateTime v) { this.readAt = v; }
    public Employee getRecipient() { return recipient; } public void setRecipient(Employee v) { this.recipient = v; }
}
