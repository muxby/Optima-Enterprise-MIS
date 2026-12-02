package optima.ui;

import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import optima.dao.DatabaseConnection;
import optima.dao.DatabaseSetup;

/**
 * First-run screen: the user confirms the SQLite database file path, tests it, lets the app
 * create its tables when they are missing, and continues to the login.
 */
public class ConnectionSetupView {
    private final VBox root = new VBox(14);
    private final DatabaseConnection db = DatabaseConnection.getInstance();
    private final DatabaseSetup setup = new DatabaseSetup();
    private final TextField connection = new TextField();
    private final Label state = new Label();
    private final Button test = new Button("Test connection");
    private final Button create = new Button("Create tables and sample data");
    private final Button proceed = new Button("Continue to sign in");

    public ConnectionSetupView(Runnable onReady, String problem) {
        Label heading = new Label("SQLite Database Setup");
        heading.getStyleClass().add("view-title");
        Label steps = Ui.note("Optima stores its data locally in a SQLite database file.\n"
                + "Keep the default jdbc:sqlite:optima.db or enter another file path, then test and create the tables.");
        connection.setPromptText("jdbc:sqlite:optima.db");
        connection.setText(db.getUrl().isBlank() ? "jdbc:sqlite:optima.db" : db.getUrl());
        GridPane form = Ui.form();
        Ui.row(form, "SQLite database", connection);
        state.setWrapText(true);
        state.setMaxWidth(Double.MAX_VALUE);
        if (problem != null && !problem.isBlank()) {
            show(problem, "banner-error");
        } else {
            show("Choose Test connection, then Create tables and sample data.", "banner-hint");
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
        if (text.isEmpty()) {
            text = "jdbc:sqlite:optima.db";
            connection.setText(text);
        }
        String url = text;
        background("Testing the SQLite database...", () -> {
            db.configure(url, "", "");
            setup.testConnection();
            db.save();
            return setup.isSchemaInstalled();
        }, installed -> {
            if (installed) {
                show("Connected. The Optima tables are in place. Settings saved to config.properties.", "banner-ok");
                proceed.setDisable(false);
                create.setDisable(true);
            } else {
                show("Connected and saved. This SQLite database has no Optima tables yet - choose Create tables and sample data.",
                        "banner-hint");
                create.setDisable(false);
                proceed.setDisable(true);
            }
        });
    }

    private void createTables() {
        background("Creating the tables and sample data...", () -> {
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

    /** Runs database work off the UI thread so the window stays responsive. */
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
