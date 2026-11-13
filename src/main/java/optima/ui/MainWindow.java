package optima.ui;

import java.util.function.Supplier;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import optima.controller.Modules;
import optima.model.UserAccount;
import optima.service.AuthenticationService;

/** Application shell: a sidebar listing the modules the signed-in role may use, and the open view. */
public class MainWindow {
    private final BorderPane root = new BorderPane();
    private final VBox nav = new VBox(3);
    private final ToggleGroup group = new ToggleGroup();
    private final UserAccount user;
    private Label pendingSection;
    private BaseView current;

    public MainWindow(UserAccount user, Runnable onLogout) {
        this.user = user;
        Label brand = new Label("Optima");
        brand.getStyleClass().add("brand");
        Label who = new Label(user.getDisplayName() + "\n" + user.getRoleName());
        who.getStyleClass().add("who");
        who.setWrapText(true);
        nav.getChildren().addAll(brand, who);

        ToggleButton home = entry("Home", null, () -> new HomeView(user));
        section("Self service");
        entry("My Requests", Modules.REQUEST, () -> new RequestPortalView(user));
        entry("My Reimbursements", Modules.REIMBURSEMENT, () -> new ReimbursementPortalView(user));
        entry("Meeting Rooms", Modules.ROOM_BOOKING, () -> new MeetingRoomView(user));
        section("Operations");
        entry("Request Queue", Modules.REQUEST_QUEUE, () -> new RequestQueueView(user));
        entry("Claims Processing", Modules.CLAIM_PROCESSING, () -> new ClaimsProcessingView(user));
        entry("Petty Cash", Modules.PETTY_CASH, () -> new PettyCashView(user));
        entry("Inventory", Modules.INVENTORY, () -> new InventoryView(user));
        entry("Employee Records", Modules.EMPLOYEE_RECORDS, () -> new EmployeeRecordsView(user));
        entry("IT Assets", Modules.ASSET, () -> new AssetAllocationView(user));
        entry("Announcements", Modules.ANNOUNCEMENT, () -> new AnnouncementView(user));
        entry("Reports", Modules.REPORTS, () -> new ReportsView(user));
        section("Administration");
        entry("User Access", Modules.USER_ACCESS, () -> new UserAccessView(user));
        entry("Configuration", Modules.CONFIGURATION, () -> new ConfigurationView(user));
        entry("Backup", Modules.BACKUP, () -> new BackupView(user));

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Button password = new Button("Change password");
        password.setOnAction(e -> {
            if (LoginView.changePassword(new AuthenticationService(), user, null, false)) {
                Dialogs.get().info("Optima", "Password changed", "Use the new password the next time you sign in.");
            }
        });
        Button logout = new Button("Sign out");
        logout.setOnAction(e -> onLogout.run());
        for (Button b : new Button[] {password, logout}) {
            b.setMaxWidth(Double.MAX_VALUE);
            b.getStyleClass().add("nav-action");
        }
        nav.getChildren().addAll(spacer, password, logout);
        nav.setPadding(new Insets(18, 12, 16, 12));
        nav.getStyleClass().add("sidebar");
        nav.setPrefWidth(210);
        ScrollPane navScroll = new ScrollPane(nav);
        navScroll.setFitToWidth(true);
        navScroll.setFitToHeight(true);
        navScroll.getStyleClass().add("sidebar-scroll");
        root.setLeft(navScroll);
        home.fire();
    }

    private void section(String name) {
        Label label = new Label(name.toUpperCase());
        label.getStyleClass().add("nav-section");
        pendingSection = label; // shown only when the role can open at least one entry below it
    }

    /** Adds a navigation entry when the user's role may view the module (module null = always). */
    private ToggleButton entry(String label, String module, Supplier<BaseView> view) {
        ToggleButton button = new ToggleButton(label);
        button.setToggleGroup(group);
        button.setMaxWidth(Double.MAX_VALUE);
        button.getStyleClass().add("nav-button");
        button.setOnAction(e -> {
            button.setSelected(true);
            Ui.run(root, () -> open(view));
        });
        if (module == null || (user.getRole() != null && user.getRole().grants(module, Modules.VIEW))) {
            if (pendingSection != null) {
                nav.getChildren().add(pendingSection);
                pendingSection = null;
            }
            nav.getChildren().add(button);
        }
        return button;
    }

    private void open(Supplier<BaseView> view) {
        try {
            current = view.get();
            root.setCenter(current.getRoot());
            current.show();
        } catch (RuntimeException ex) {
            current = null;
            Label error = new Label("This screen could not be opened:\n" + ex.getMessage());
            error.setWrapText(true);
            error.setPadding(new Insets(30));
            root.setCenter(error);
        }
    }

    public BorderPane getRoot() {
        return root;
    }

    /** The view that is open at the moment (null when a screen failed to open). */
    public BaseView getCurrentView() {
        return current;
    }
}
