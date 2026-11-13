package optima.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import optima.dao.DatabaseConnection;
import optima.dao.DatabaseSetup;

/**
 * First-run screen: the user pastes the Supabase connection string, tests it, lets the app create
 * its tables when they are missing, and continues to the login.
 */
public class ConnectionSetupView {
    private final VBox root = new VBox(14);
    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final DatabaseSetup setup = new DatabaseSetup();
    private final TextArea connection = new TextArea();
    private final TextField user = new TextField();
    private final PasswordField password = new PasswordField();
    private final Label state = new Label();
    private final Button test = new Button("Test connection");
    private final Button create = new Button("Create tables and sample data");
    private final Button proceed = new Button("Continue to sign in");

    public ConnectionSetupView(Runnable onReady, String problem) {
        Label heading = new Label("Connect to Supabase");
        heading.getStyleClass().add("view-title");
        Label steps = Ui.note("1. In the Supabase dashboard open your project and choose Connect.\n"
                + "2. Under Connection string pick Session pooler and copy the URI.\n"
                + "3. Paste it below and enter your database password.\n"
                + "Full instructions: docs/SUPABASE_SETUP.md");
        connection.setPromptText("postgresql://postgres.<project-ref>:[YOUR-PASSWORD]@aws-0-<region>.pooler.supabase.com:5432/postgres");
        connection.setPrefRowCount(3);
        connection.setWrapText(true);
        if (db.getUrl().startsWith("jdbc:postgresql:") && !db.getUrl().contains("YOUR-")) {
            connection.setText(db.getUrl());
            user.setText(db.getUser());
        }
        user.setPromptText("Only needed when the connection string does not contain the user");
        GridPane form = Ui.form();
        Ui.row(form, "Connection string", connection);
        Ui.row(form, "Database password", password);
        Ui.row(form, "User (optional)", user);
        state.setWrapText(true);
        state.setMaxWidth(Double.MAX_VALUE);
        if (problem != null && !problem.isBlank()) {
            show(problem, "banner-error");
        } else {
            show("Enter the connection details and choose Test connection.", "banner-hint");
        }
        test.getStyleClass().add("primary");
        create.setDisable(true);
        proceed.setDisable(true);
        test.setOnAction(e -> testConnection());
        create.setOnAction(e -> createTables());
        proceed.setOnAction(e -> onReady.run());
        root.getChildren().addAll(heading, steps, form, state, Ui.bar(test, create, proceed));
        root.setPadding(new Insets(34, 44, 34, 44));
        root.getStyleClass().add("login");
        if (problem != null && problem.startsWith("Connected")) {
            create.setDisable(false); // connection works, only the tables are missing
        }
    }

    public VBox getRoot() {
        return root;
    }

    private void show(String text, String style) {
        state.getStyleClass().removeAll("banner-ok", "banner-error", "banner-hint");
        state.getStyleClass().add(style);
        state.setText(text);
    }

    private void testConnection() {
        String text = connection.getText().trim();
        String pwd = password.getText();
        if (text.isEmpty()) {
            show("Paste the connection string first.", "banner-error");
            return;
        }
        if (text.contains("[YOUR-PASSWORD]")) {
            if (pwd.isEmpty()) {
                show("Enter the database password (it replaces [YOUR-PASSWORD] in the connection string).", "banner-error");
                return;
            }
            text = text.replace("[YOUR-PASSWORD]", pwd);
            pwd = "";
        }
        if (!text.startsWith("postgresql://") && !text.startsWith("postgres://") && !text.startsWith("jdbc:postgresql://")) {
            show("The connection string must start with postgresql:// (copy the URI that Supabase shows).", "banner-error");
            return;
        }
        String url = text;
        String secret = pwd;
        String userName = user.getText();
        background("Testing the connection...", () -> {
            db.configure(url, userName, secret);
            setup.testConnection();
            db.save();
            return setup.isSchemaInstalled();
        }, installed -> {
            if (installed) {
                show("Connected. The Optima tables are in place. The settings were saved to config.properties.", "banner-ok");
                proceed.setDisable(false);
                create.setDisable(true);
            } else {
                show("Connected and saved. This database has no Optima tables yet - choose Create tables and sample data.",
                        "banner-hint");
                create.setDisable(false);
                proceed.setDisable(true);
            }
        });
    }

    private void createTables() {
        background("Creating the tables and sample data (this can take a minute)...", () -> {
            if (!setup.isSchemaInstalled()) {
                setup.installSchema();
            }
            return true;
        }, done -> {
            show("The tables and sample data were created. Continue to sign in.", "banner-ok");
            create.setDisable(true);
            proceed.setDisable(false);
        });
    }

    /** Runs database work off the UI thread so the window stays responsive while the network is slow. */
    private <T> void background(String busyText, Callable<T> work, Consumer<T> onSuccess) {
        show(busyText, "banner-hint");
        test.setDisable(true);
        boolean createWasDisabled = create.isDisabled();
        create.setDisable(true);
        Thread worker = new Thread(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> {
                    test.setDisable(false);
                    onSuccess.accept(result);
                });
            } catch (Exception e) {
                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                Platform.runLater(() -> {
                    test.setDisable(false);
                    create.setDisable(createWasDisabled);
                    show(message, "banner-error");
                });
            }
        }, "optima-setup");
        worker.setDaemon(true);
        worker.start();
    }
}
