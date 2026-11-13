package optima.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import optima.model.UserAccount;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/**
 * Base of the boundary classes. GRASP Low Coupling / Model-View separation: a view only forwards
 * the actor's gestures (the SSD system operations) to exactly one use-case controller and shows
 * what the controller returns; it holds no business logic.
 */
public abstract class BaseView {
    protected String title;
    protected UserAccount currentUser;
    protected final BorderPane root = new BorderPane();
    /** One-line feedback under the title: green for success, red for problems. */
    protected final Label status = new Label();

    protected BaseView(String title, UserAccount currentUser) {
        this.title = title;
        this.currentUser = currentUser;
        bindController();
        Label heading = new Label(title);
        heading.getStyleClass().add("view-title");
        status.setWrapText(true);
        status.setMaxWidth(Double.MAX_VALUE);
        status.managedProperty().bind(status.visibleProperty());
        status.setVisible(false);
        VBox top = new VBox(10, heading, status);
        top.setPadding(new Insets(20, 24, 6, 24));
        root.setTop(top);
    }

    /** Builds the screen and loads its data (called when the view is opened). */
    public abstract void show();

    /** Creates this view's use-case controller. */
    protected abstract void bindController();

    public BorderPane getRoot() {
        return root;
    }

    public String getTitle() {
        return title;
    }

    /** The text of the feedback line (empty when nothing is shown). */
    public String getStatusText() {
        return status.isVisible() ? status.getText() : "";
    }

    /** True when the feedback line currently shows a problem. */
    public boolean isShowingError() {
        return status.isVisible() && status.getStyleClass().contains("banner-error");
    }

    /** Puts the view's content into a scrollable centre area. */
    protected void setContent(Node... nodes) {
        VBox box = new VBox(16, nodes);
        box.setPadding(new Insets(10, 24, 24, 24));
        ScrollPane scroll = new ScrollPane(box);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("content-scroll");
        root.setCenter(scroll);
    }

    private void banner(String text, String style) {
        status.getStyleClass().removeAll("banner-ok", "banner-error", "banner-hint");
        status.getStyleClass().add(style);
        status.setText(text);
        status.setVisible(text != null && !text.isBlank());
    }

    /** Confirms a completed step. */
    protected void ok(String message) {
        banner(message, "banner-ok");
    }

    /** Neutral guidance (what to do next). */
    protected void hint(String message) {
        banner(message, "banner-hint");
    }

    protected void clearMessage() {
        banner("", "banner-hint");
    }

    public void showError(String message) {
        banner(message == null || message.isBlank() ? "The operation could not be completed." : message, "banner-error");
    }

    /** Shows what a controller returned: problems in red, success in green. */
    public void displayResult(Object result) {
        if (result instanceof OperationResult r) {
            if (r.isSuccess()) {
                ok("Done" + (r.getReference() == null ? "" : ": " + r.getReference())
                        + (r.getMessage() == null ? "" : " - " + r.getMessage()));
            } else {
                showError(r.getMessage());
            }
        } else if (result instanceof ValidationResult v) {
            if (v.isValid()) {
                clearMessage();
            } else {
                showError(describe(v));
            }
        } else if (result != null) {
            ok(result.toString());
        }
    }

    /** Validation errors as readable lines ("field: message" becomes "message"). */
    protected static String describe(ValidationResult v) {
        StringBuilder b = new StringBuilder();
        for (String error : v.getErrors()) {
            int colon = error.indexOf(": ");
            b.append(b.length() == 0 ? "" : "\n").append(colon > 0 && colon < 30 ? error.substring(colon + 2) : error);
        }
        return b.toString();
    }

    /** Message that must be acknowledged (for example a temporary password). */
    protected void info(String header, String body) {
        Dialogs.get().info(title, header, body);
    }

    /** The review step before something is saved. */
    protected boolean confirm(String question, String details) {
        return Dialogs.get().confirm(title, question, details);
    }

    /** Runs a gesture and shows any failure (permission, validation, database) in the feedback line. */
    protected void attempt(Runnable gesture) {
        try {
            gesture.run();
        } catch (RuntimeException e) {
            showError(e.getMessage() == null ? e.toString() : e.getMessage());
        }
    }

    /** A button for a gesture: clears old feedback, shows a wait cursor and reports failures. */
    protected Button button(String text, Runnable gesture) {
        Button b = new Button(text);
        b.setOnAction(e -> Ui.run(b, () -> {
            clearMessage();
            attempt(gesture);
        }));
        return b;
    }

    /** The main action of a form. */
    protected Button primary(String text, Runnable gesture) {
        Button b = button(text, gesture);
        b.getStyleClass().add("primary");
        return b;
    }
}
