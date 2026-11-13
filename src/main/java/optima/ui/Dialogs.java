package optima.ui;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextInputDialog;

/**
 * The few modal dialogs the views use (confirm, acknowledge, ask for one line of text).
 * They go through one replaceable handler so that automated UI tests can answer them.
 */
public final class Dialogs {
    /** What a dialog implementation must offer. */
    public interface Handler {
        boolean confirm(String title, String question, String details);

        void info(String title, String header, String details);

        /** Returns the entered text, or null when the user cancelled. */
        String prompt(String title, String question);
    }

    private static Handler handler = new Handler() {
        @Override
        public boolean confirm(String title, String question, String details) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
            alert.setTitle(title);
            alert.setHeaderText(question);
            alert.setContentText(details);
            alert.getDialogPane().setMinWidth(520);
            return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
        }

        @Override
        public void info(String title, String header, String details) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle(title);
            alert.setHeaderText(header);
            alert.setContentText(details);
            alert.getDialogPane().setMinWidth(520);
            alert.showAndWait();
        }

        @Override
        public String prompt(String title, String question) {
            TextInputDialog dialog = new TextInputDialog();
            dialog.setTitle(title);
            dialog.setHeaderText(question);
            dialog.getDialogPane().setMinWidth(520);
            return dialog.showAndWait().orElse(null);
        }
    };

    private Dialogs() {
    }

    public static Handler get() {
        return handler;
    }

    public static void setHandler(Handler replacement) {
        handler = replacement;
    }
}
