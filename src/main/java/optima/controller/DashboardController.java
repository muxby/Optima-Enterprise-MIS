package optima.controller;

import java.util.List;

import optima.model.Announcement;
import optima.model.AnnouncementRead;
import optima.model.Notification;
import optima.model.UserAccount;

/** Supplies the home screen: the user's unread notifications and visible announcements. */
public class DashboardController extends UseCaseController {

    public DashboardController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<Notification> getUnreadNotifications() {
        return persistence.findUnreadNotifications(currentUser);
    }

    public void markNotificationsRead() {
        persistence.markAllNotificationsRead(currentUser);
    }

    public List<Announcement> getAnnouncements() {
        return currentUser.getEmployee() == null ? List.of() : persistence.findVisibleAnnouncements(currentUser.getEmployee());
    }

    /** Sets readAt on the employee's read receipt the first time the announcement is opened. */
    public void markAnnouncementRead(Announcement announcement) {
        for (AnnouncementRead read : announcement.getReads()) {
            if (read.getReadAt() == null) {
                read.markRead();
                persistence.markAnnouncementRead(read);
            }
        }
    }
}
