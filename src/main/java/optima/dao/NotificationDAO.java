package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.Notification;
import optima.model.UserAccount;

public class NotificationDAO extends JdbcRepository<Notification, Long> {
    public NotificationDAO() {
        super("notification", "notification_id");
    }

    @Override
    protected Notification mapRow(ResultSet rs) throws SQLException {
        Notification n = new Notification(userRef(rs.getString("recipient")), rs.getString("message"),
                rs.getString("reference"));
        n.setNotificationId(rs.getLong("notification_id"));
        n.setCreatedAt(dateTime(rs, "created_at"));
        n.setRead(rs.getBoolean("is_read"));
        return n;
    }

    @Override
    public void save(Notification n) {
        n.setNotificationId(insertReturningId("insert into notification (recipient, message, reference, created_at, "
                + "is_read) values (?, ?, ?, ?, ?) returning notification_id",
                username(n.getRecipient()), n.getMessage(), n.getReference(), n.getCreatedAt(), n.isRead()));
    }

    @Override
    public void update(Notification n) {
        execute("update notification set is_read = ? where notification_id = ?", n.isRead(), n.getNotificationId());
    }

    public List<Notification> findUnread(UserAccount recipient) {
        return query(baseSelect() + " where t.recipient = ? and t.is_read = false order by t.created_at desc",
                this::mapRow, recipient.getUsername());
    }

    public void markAllRead(UserAccount recipient) {
        execute("update notification set is_read = true where recipient = ? and is_read = false", recipient.getUsername());
    }

    /** Active accounts that hold the given role. */
    public List<UserAccount> findRecipientsByRole(String roleName) {
        return query("select u.username from user_account u join role r on r.role_id = u.role_id "
                + "where lower(r.role_name) = lower(?) and u.account_status = 'ACTIVE'",
                rs -> userRef(rs.getString(1)), roleName);
    }
}
