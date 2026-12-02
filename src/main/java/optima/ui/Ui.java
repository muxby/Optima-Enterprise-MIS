package optima.ui;

import java.io.File;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javafx.animation.PauseTransition;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Small helpers shared by the views: tables, forms, formatting and parsing. */
final class Ui {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    /** Set -Doptima.sync=true to run gestures immediately (used by automated UI tests). */
    private static final boolean SYNC = Boolean.getBoolean("optima.sync");

    private Ui() {
    }

    /** Fluent builder for a read-only table: new Ui.Cols<Room>().add("Name", r -> r.getRoomName()).build(). */
    static final class Cols<T> {
        private final TableView<T> table = new TableView<>();

        Cols<T> add(String title, Function<T, Object> value) {
            TableColumn<T, String> column = new TableColumn<>(title);
            column.setCellValueFactory(data -> new ReadOnlyStringWrapper(fmt(value.apply(data.getValue()))));
            table.getColumns().add(column);
            return this;
        }

        TableView<T> build() {
            return build("Nothing to show yet");
        }

        TableView<T> build(String emptyText) {
            table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
            Label empty = new Label(emptyText);
            empty.getStyleClass().add("note");
            table.setPlaceholder(empty);
            table.setPrefHeight(220);
            return table;
        }
    }

    /** Text shown for any value: dates as 2026-11-13, amounts with separators, enums as "In review". */
    static String fmt(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dt) {
            return DATE_TIME.format(dt);
        }
        if (value instanceof LocalDate d) {
            return DATE.format(d);
        }
        if (value instanceof BigDecimal d) {
            return String.format("%,.2f", d);
        }
        if (value instanceof Boolean b) {
            return b ? "Yes" : "No";
        }
        if (value instanceof Duration d) {
            return d.toHours() + " h " + d.toMinutesPart() + " min";
        }
        if (value instanceof Enum<?> e) {
            String name = e.name().replace('_', ' ').toLowerCase();
            return Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }
        return value.toString();
    }

    static String money(Object amount) {
        return "PKR " + fmt(amount);
    }

    // ---- controls -----------------------------------------------------------------------------

    /** Date picker that shows and accepts dates as YYYY-MM-DD. */
    static DatePicker datePicker(LocalDate initial) {
        DatePicker picker = new DatePicker(initial);
        picker.setPromptText("YYYY-MM-DD");
        picker.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : DATE.format(date);
            }

            @Override
            public LocalDate fromString(String text) {
                try {
                    return text == null || text.isBlank() ? null : LocalDate.parse(text.trim(), DATE);
                } catch (RuntimeException e) {
                    return null;
                }
            }
        });
        return picker;
    }

    /** Combo box that shows its values with fmt() (so enums read "Stock in" rather than STOCK_IN). */
    static <T> ComboBox<T> combo(String prompt) {
        ComboBox<T> box = new ComboBox<>();
        box.setPromptText(prompt);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(T value) {
                return fmt(value);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        });
        return box;
    }

    static GridPane form() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(9);
        return grid;
    }

    /** Adds a "label: field" row to a form grid. */
    static void row(GridPane grid, String label, Node field) {
        int r = grid.getRowCount();
        Label l = new Label(label);
        l.getStyleClass().add("form-label");
        grid.add(l, 0, r);
        grid.add(field, 1, r);
        if (field instanceof Region region && !(field instanceof HBox)) {
            region.setPrefWidth(340);
        }
    }

    static VBox section(String title, Node... children) {
        Label heading = new Label(title);
        heading.getStyleClass().add("section-title");
        VBox box = new VBox(10);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(16));
        box.getChildren().add(heading);
        box.getChildren().addAll(children);
        return box;
    }

    static HBox bar(Node... nodes) {
        HBox box = new HBox(8, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    static Label note(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("note");
        return l;
    }

    /** A wrapping label for record details. */
    static Label details(String text) {
        Label l = new Label(text);
        l.setWrapText(true);
        l.getStyleClass().add("details");
        return l;
    }

    /**
     * Runs a gesture that talks to the database: the control is disabled and a wait cursor shown
     * while it runs, so a slow connection cannot cause a double submission.
     */
    static void run(Node source, Runnable gesture) {
        Scene scene = source.getScene();
        if (SYNC || scene == null) {
            gesture.run();
            return;
        }
        source.setDisable(true);
        scene.setCursor(Cursor.WAIT);
        PauseTransition paint = new PauseTransition(javafx.util.Duration.millis(40));
        paint.setOnFinished(e -> javafx.application.Platform.runLater(() -> {
            try {
                gesture.run();
            } finally {
                source.setDisable(false);
                scene.setCursor(Cursor.DEFAULT);
            }
        }));
        paint.play();
    }

    // ---- parsing ------------------------------------------------------------------------------

    /** Amount typed by the user, or null when it is not a number. */
    static BigDecimal decimal(String text) {
        try {
            return new BigDecimal(text.trim().replace(",", ""));
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Whole number typed by the user, or the fallback when it is not a number. */
    static int integer(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    /** Half-hour slots of a day for time pickers. */
    static List<LocalTime> timeSlots() {
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t = LocalTime.of(7, 0); !t.isAfter(LocalTime.of(21, 0)); t = t.plusMinutes(30)) {
            slots.add(t);
        }
        return slots;
    }

    /** Opens a stored file (receipt, attachment, PDF) with the desktop's default application. */
    static boolean openFile(String path) {
        if (path == null || !new File(path).isFile()) {
            return false;
        }
        if (SYNC || !java.awt.Desktop.isDesktopSupported()) {
            return true;
        }
        Thread opener = new Thread(() -> {
            try {
                java.awt.Desktop.getDesktop().open(new File(path));
            } catch (Exception ignored) {
                // no application is registered for this file type
            }
        }, "open-file");
        opener.setDaemon(true);
        opener.start();
        return true;
    }
}
