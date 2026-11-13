package optima.service;

import optima.model.UserAccount;

/** GRASP Indirection: decouples controllers from how notifications are stored or delivered. */
public interface INotificationService {
    void notifyUser(UserAccount recipient, String message, String reference);

    void notifyRole(String roleName, String message, String reference);
}
