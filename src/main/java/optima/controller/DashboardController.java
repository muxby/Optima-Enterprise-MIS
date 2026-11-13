package optima.controller;

import java.util.List;

import optima.dao.AnnouncementDAO;
import optima.dao.NotificationDAO;
import optima.model.Announcement;
import optima.model.AnnouncementRead;
import optima.model.Notification;
import optima.model.UserAccount;

/** Supplies the home screen: the user's unread notifications and visible announcements. */
public class DashboardController extends UseCaseController {
    private final NotificationDAO notificationDAO = new NotificationDAO();
    private final AnnouncementDAO announcementDAO = new AnnouncementDAO();

    public DashboardController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<Notification> getUnreadNotifications() {
        return notificationDAO.findUnread(currentUser);
    }

    public void markNotificationsRead() {
        notificationDAO.markAllRead(currentUser);
    }

    public List<Announcement> getAnnouncements() {
        return currentUser.getEmployee() == null ? List.of() : announcementDAO.findVisibleFor(currentUser.getEmployee());
    }

    /** Sets readAt on the employee's read receipt the first time the announcement is opened. */
    public void markAnnouncementRead(Announcement announcement) {
        for (AnnouncementRead read : announcement.getReads()) {
            if (read.getReadAt() == null) {
                read.markRead();
                announcementDAO.markRead(read);
            }
        }
    }
}
