package optima;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import optima.dao.DatabaseConnection;
import optima.dao.DatabaseSetup;
import optima.model.UserAccount;
import optima.service.AuthenticationService;
import optima.ui.ConnectionSetupView;
import optima.ui.LoginView;
import optima.ui.MainWindow;

/** JavaFX application: connects to Supabase, shows the login screen, then the main window. */
public class Main extends Application {
    private Stage stage;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        stage.setTitle("Optima");
        stage.setMinWidth(980);
        stage.setMinHeight(640);
        connect();
        stage.show();
    }

    /** Checks the database in the background, then opens the login or the connection set-up screen. */
    private void connect() {
        Label label = new Label("Connecting to the database...");
        VBox box = new VBox(14, new ProgressIndicator(), label);
        box.setAlignment(Pos.CENTER);
        show(box, 520, 560);
        Thread worker = new Thread(() -> {
            try {
                DatabaseSetup setup = new DatabaseSetup();
                setup.testConnection();
                if (!setup.isSchemaInstalled()) {
                    Platform.runLater(() -> showSetup("Connected, but the Optima tables have not been created yet."));
                    return;
                }
                boolean demo = new AuthenticationService().ensureDemoAccounts();
                Platform.runLater(() -> showLogin(demo));
            } catch (RuntimeException e) {
                String message = e.getMessage();
                Platform.runLater(() -> showSetup(message));
            }
        }, "optima-connect");
        worker.setDaemon(true);
        worker.start();
    }

    private void showSetup(String problem) {
        show(new ConnectionSetupView(this::connect, problem).getRoot(), 640, 640);
    }

    private void showLogin(boolean demoAccountsCreated) {
        show(new LoginView(this::showMainWindow, () -> showSetup(null), demoAccountsCreated).getRoot(), 520, 560);
    }

    private void showMainWindow(UserAccount user) {
        show(new MainWindow(user, () -> showLogin(false)).getRoot(), 1280, 800);
    }

    private void show(Parent root, double width, double height) {
        Scene scene = new Scene(root, width, height);
        scene.getStylesheets().add(Main.class.getResource("/optima/styles.css").toExternalForm());
        stage.setScene(scene);
        stage.centerOnScreen();
    }

    @Override
    public void stop() {
        DatabaseConnection.getInstance().close();
    }
}
