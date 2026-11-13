package optima.ui;

import java.util.List;

import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;

import optima.controller.DashboardController;
import optima.model.Announcement;
import optima.model.Notification;
import optima.model.UserAccount;

/** Home screen: announcements addressed to the employee and unread in-app notifications. */
public class HomeView extends BaseView {
    private DashboardController controller;
    private final TableView<Notification> notifications = new Ui.Cols<Notification>()
            .add("Received", Notification::getCreatedAt)
            .add("Reference", Notification::getReference)
            .add("Message", Notification::getMessage).build("You have no unread notifications");

    public HomeView(UserAccount user) {
        super("Home", user);
    }

    @Override
    protected void bindController() {
        controller = new DashboardController(currentUser);
    }

    @Override
    public void show() {
        attempt(() -> {
            VBox announcements = new VBox(10);
            List<Announcement> list = controller.getAnnouncements();
            if (list.isEmpty()) {
                announcements.getChildren().add(Ui.note("There are no announcements for you at the moment."));
            }
            for (Announcement a : list) {
                boolean unread = a.getReads().stream().anyMatch(r -> r.getReadAt() == null);
                Label head = new Label(a.getTitle() + (a.isPinned() ? "  (Important)" : "") + (unread ? "  - new" : ""));
                head.getStyleClass().add(a.isPinned() ? "pinned-title" : "item-title");
                Label meta = Ui.note(Ui.fmt(a.getPublishAt()) + "  |  " + a.getCategory() + "  |  "
                        + (a.getAuthor() == null ? "-" : a.getAuthor().getUsername()));
                Label body = Ui.details(a.getMessage());
                VBox card = new VBox(4, head, meta, body);
                card.getStyleClass().add(a.isPinned() ? "announcement-pinned" : "announcement");
                announcements.getChildren().add(card);
                if (unread) {
                    controller.markAnnouncementRead(a); // opened -> read receipt
                }
            }
            notifications.getItems().setAll(controller.getUnreadNotifications());
            setContent(Ui.section("Announcements", announcements),
                    Ui.section("Notifications", notifications, Ui.bar(button("Mark all as read", () -> {
                        controller.markNotificationsRead();
                        notifications.getItems().clear();
                    }))));
        });
    }
}
