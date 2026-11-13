package optima.ui;

import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import optima.model.UserAccount;
import optima.service.AuthenticationService;
import optima.service.OperationResult;

/** Sign-in screen (precondition of every use case: an authenticated actor). */
public class LoginView {
    private final VBox root = new VBox(12);
    private final AuthenticationService auth = new AuthenticationService();

    public LoginView(Consumer<UserAccount> onLogin, Runnable onDatabaseSettings, boolean demoAccountsCreated) {
        Label logo = new Label("Optima");
        logo.getStyleClass().add("login-logo");
        Label tagline = Ui.note("Enterprise Administration and Management Information System");
        TextField username = new TextField();
        username.setPromptText("Username");
        PasswordField password = new PasswordField();
        password.setPromptText("Password");
        Label message = new Label();
        message.setWrapText(true);
        message.getStyleClass().add("error-text");
        Button signIn = new Button("Sign in");
        signIn.getStyleClass().add("primary");
        signIn.setDefaultButton(true);
        signIn.setMaxWidth(Double.MAX_VALUE);
        signIn.setOnAction(e -> Ui.run(signIn, () -> {
            try {
                message.setText("");
                OperationResult result = auth.login(username.getText(), password.getText());
                if (!result.isSuccess()) {
                    message.setText(result.getMessage());
                    password.clear();
                    return;
                }
                UserAccount account = (UserAccount) result.get("account");
                if (account.isMustChangePassword() && !changePassword(auth, account, password.getText(), true)) {
                    message.setText("You must change your temporary password before continuing.");
                    return;
                }
                onLogin.accept(account);
            } catch (RuntimeException ex) {
                message.setText(ex.getMessage());
            }
        }));
        Hyperlink settings = new Hyperlink("Database connection settings");
        settings.setOnAction(e -> onDatabaseSettings.run());
        root.getChildren().addAll(logo, tagline, username, password, signIn, message);
        if (demoAccountsCreated) {
            Label demo = Ui.note("Demo accounts were created for this new database: admin, hr, itmanager, adminmgr, "
                    + "finance, executive, zainab, omar.\nPassword for all of them: " + AuthenticationService.DEMO_PASSWORD);
            demo.getStyleClass().add("banner-hint");
            root.getChildren().add(demo);
        }
        root.getChildren().add(settings);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(40, 90, 40, 90));
        root.getStyleClass().add("login");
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
