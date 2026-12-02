package optima.ui;

import java.util.List;
import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import optima.dao.UserAccountDAO;
import optima.model.UserAccount;
import optima.service.AuthenticationService;
import optima.service.OperationResult;

/** Sign-in screen (precondition of every use case: an authenticated actor). */
public class LoginView {
    private final VBox root = new VBox();
    private final AuthenticationService auth = new AuthenticationService();

    public LoginView(Consumer<UserAccount> onLogin, Runnable onDatabaseSettings, boolean demoAccountsCreated) {
        Label logo = new Label("Optima");
        logo.getStyleClass().add("login-logo");
        Label tagline = Ui.note("Enterprise Administration & Management Information System");
        tagline.setWrapText(true);
        tagline.setAlignment(Pos.CENTER);

        Label userLabel = new Label("Username");
        userLabel.getStyleClass().add("login-field-label");
        TextField username = new TextField();
        username.setPromptText("Enter your username (e.g. admin)");
        username.getStyleClass().add("login-input");

        Label passLabel = new Label("Password");
        passLabel.getStyleClass().add("login-field-label");
        PasswordField password = new PasswordField();
        password.setPromptText("Enter your password");
        password.getStyleClass().add("login-input");

        TextField passwordVisible = new TextField();
        passwordVisible.setPromptText("Enter your password");
        passwordVisible.getStyleClass().add("login-input");
        passwordVisible.setManaged(false);
        passwordVisible.setVisible(false);
        passwordVisible.textProperty().bindBidirectional(password.textProperty());

        StackPane passwordStack = new StackPane(password, passwordVisible);
        HBox.setHgrow(passwordStack, Priority.ALWAYS);

        ToggleButton togglePassword = new ToggleButton("Show");
        togglePassword.getStyleClass().add("toggle-password");
        togglePassword.setFocusTraversable(false);
        togglePassword.selectedProperty().addListener((obs, oldVal, show) -> {
            passwordVisible.setVisible(show);
            passwordVisible.setManaged(show);
            password.setVisible(!show);
            password.setManaged(!show);
            togglePassword.setText(show ? "Hide" : "Show");
            if (show) {
                passwordVisible.requestFocus();
                passwordVisible.positionCaret(passwordVisible.getText().length());
            } else {
                password.requestFocus();
                password.positionCaret(password.getText().length());
            }
        });

        HBox passwordRow = new HBox(8, passwordStack, togglePassword);
        passwordRow.setAlignment(Pos.CENTER_LEFT);

        Label message = new Label();
        message.setWrapText(true);
        message.getStyleClass().add("error-text");
        message.setManaged(false);
        message.setVisible(false);

        Button signIn = new Button("Sign in");
        signIn.getStyleClass().addAll("primary", "login-submit");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> Ui.run(signIn, () -> {
            try {
                setError(message, "");
                OperationResult result = auth.login(username.getText(), password.getText());
                if (!result.isSuccess()) {
                    setError(message, result.getMessage());
                    password.clear();
                    return;
                }
                UserAccount account = (UserAccount) result.get("account");
                if (account.isMustChangePassword() && !changePassword(auth, account, password.getText(), true)) {
                    setError(message, "You must change your temporary password before continuing.");
                    return;
                }
                onLogin.accept(account);
            } catch (RuntimeException ex) {
                setError(message, ex.getMessage());
            }
        }));

        Hyperlink hintLink = new Hyperlink("Hint: View all usernames & roles");
        hintLink.getStyleClass().add("login-link");
        hintLink.setOnAction(e -> showAccountsHintDialog(username));

        Hyperlink settings = new Hyperlink("Database connection settings");
        settings.getStyleClass().add("login-link");
        settings.setOnAction(e -> onDatabaseSettings.run());

        HBox linksRow = new HBox(16, hintLink, settings);
        linksRow.setAlignment(Pos.CENTER);

        VBox header = new VBox(4, logo, tagline);
        header.setAlignment(Pos.CENTER);

        VBox fields = new VBox(6, userLabel, username, passLabel, passwordRow);
        VBox.setMargin(passLabel, new Insets(8, 0, 0, 0));

        VBox card = new VBox(16, header, new Separator(), fields, signIn, message);
        if (demoAccountsCreated) {
            Label demo = Ui.note("New database initialized with demo accounts.\nDefault password: "
                    + AuthenticationService.DEMO_PASSWORD + " (click the Hint link below to pick a username).");
            demo.getStyleClass().add("banner-hint");
            demo.setMaxWidth(Double.MAX_VALUE);
            card.getChildren().add(demo);
        }
        card.getChildren().add(linksRow);
        card.setPadding(new Insets(32, 34, 28, 34));
        card.setMaxWidth(430);
        card.getStyleClass().add("login-card");

        root.getChildren().add(card);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(32));
        root.getStyleClass().add("login-shell");
    }

    private static void setError(Label label, String text) {
        boolean hasText = text != null && !text.isBlank();
        label.setText(hasText ? text : "");
        label.setVisible(hasText);
        label.setManaged(hasText);
    }

    /** Shows all usernames and roles from the database; clicking a username fills it into the login form. */
    private void showAccountsHintDialog(TextField usernameField) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Available Usernames");
        dialog.setHeaderText("Click any username to fill it in (demo password: "
                + AuthenticationService.DEMO_PASSWORD + ")");

        GridPane table = new GridPane();
        table.setHgap(18);
        table.setVgap(8);
        table.setPadding(new Insets(8, 4, 8, 4));

        Label hUser = new Label("Username");
        Label hRole = new Label("Role");
        Label hName = new Label("Name / Status");
        for (Label h : new Label[] {hUser, hRole, hName}) {
            h.getStyleClass().add("section-title");
        }
        table.addRow(0, hUser, hRole, hName);

        int row = 1;
        try {
            List<UserAccount> accounts = new UserAccountDAO().findAllWithDetails();
            for (UserAccount acc : accounts) {
                Hyperlink uLink = new Hyperlink(acc.getUsername());
                uLink.setOnAction(ev -> {
                    usernameField.setText(acc.getUsername());
                    dialog.close();
                });
                Label roleLbl = new Label(acc.getRoleName());
                String name = acc.getDisplayName() == null || acc.getDisplayName().isBlank() ? "-" : acc.getDisplayName();
                Label nameLbl = new Label(name + " (" + acc.getAccountStatus() + ")");
                nameLbl.getStyleClass().add("note");
                table.addRow(row++, uLink, roleLbl, nameLbl);
            }
        } catch (RuntimeException ex) {
            String[][] fallback = {
                {"admin", "System Administrator", "User Access, Config, Backup"},
                {"hr", "HR Manager", "Employee Records"},
                {"itmanager", "IT Manager", "IT Assets, IT Request Queue"},
                {"adminmgr", "Admin Manager", "Requests, Claims, Petty Cash, Inventory, Announcements"},
                {"finance", "Finance Manager", "Claims Approval, Petty Cash"},
                {"executive", "Executive Management", "Announcements, Reports"},
                {"zainab", "Employee", "Self-Service (Rooms, Requests, Claims)"},
                {"omar", "Employee", "Self-Service (Rooms, Requests, Claims)"}
            };
            for (String[] f : fallback) {
                Hyperlink uLink = new Hyperlink(f[0]);
                uLink.setOnAction(ev -> {
                    usernameField.setText(f[0]);
                    dialog.close();
                });
                Label roleLbl = new Label(f[1]);
                Label descLbl = new Label(f[2]);
                descLbl.getStyleClass().add("note");
                table.addRow(row++, uLink, roleLbl, descLbl);
            }
        }

        ScrollPane scroll = new ScrollPane(table);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(260);
        scroll.setPrefViewportWidth(500);
        scroll.getStyleClass().add("content-scroll");

        dialog.getDialogPane().setContent(scroll);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.showAndWait();
    }

    public VBox getRoot() {
        return root;
    }

    /** Change-password dialog; returns true when the password was changed. */
    static boolean changePassword(AuthenticationService auth, UserAccount account, String knownCurrent, boolean forced) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Change password");
        dialog.setHeaderText(forced ? "Your password is temporary. Choose a new one to continue." : "Choose a new password");
        PasswordField current = new PasswordField();
        if (knownCurrent != null) {
            current.setText(knownCurrent);
        }
        PasswordField fresh = new PasswordField();
        PasswordField repeat = new PasswordField();
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        GridPane grid = Ui.form();
        Ui.row(grid, "Current password", current);
        Ui.row(grid, "New password", fresh);
        Ui.row(grid, "Repeat new password", repeat);
        dialog.getDialogPane().setContent(new VBox(10, grid,
                Ui.note("At least 8 characters with a letter and a digit."), error));
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        final boolean[] changed = {false};
        Button ok = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.addEventFilter(javafx.event.ActionEvent.ACTION, event -> {
            if (!fresh.getText().equals(repeat.getText())) {
                error.setText("The two new passwords are not the same.");
                event.consume();
                return;
            }
            try {
                OperationResult result = auth.changePassword(account, current.getText(), fresh.getText());
                if (result.isSuccess()) {
                    changed[0] = true;
                } else {
                    error.setText(result.getMessage());
                    event.consume();
                }
            } catch (RuntimeException ex) {
                error.setText(ex.getMessage());
                event.consume();
            }
        });
        dialog.showAndWait();
        return changed[0];
    }
}
