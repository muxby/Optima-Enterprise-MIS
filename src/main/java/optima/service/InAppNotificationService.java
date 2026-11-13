package optima.service;

import optima.dao.NotificationDAO;
import optima.model.Notification;
import optima.model.UserAccount;

/** GRASP Protected Variations: in-app notifications stored in the database. */
public class InAppNotificationService implements INotificationService {
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    public void notifyUser(UserAccount recipient, String message, String reference) {
        if (recipient != null) {
            notificationDAO.save(new Notification(recipient, message, reference));
        }
    }

    @Override
    public void notifyRole(String roleName, String message, String reference) {
        for (UserAccount recipient : notificationDAO.findRecipientsByRole(roleName)) {
            notificationDAO.save(new Notification(recipient, message, reference));
        }
    }
}
