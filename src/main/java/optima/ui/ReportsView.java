package optima.ui;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;

import optima.controller.ReportController;
import optima.model.Department;
import optima.model.OperationalReport;
import optima.model.ReportData;
import optima.model.ReportDefinition;
import optima.model.UserAccount;
import optima.model.enums.OutputOption;
import optima.model.enums.ReportType;
import optima.service.DateRange;
import optima.service.OperationResult;

/** Boundary of UC-14 Generate Operational Report. */
public class ReportsView extends BaseView {
    private ReportController controller;
    private final ComboBox<ReportDefinition> definitions = Ui.combo("Select a report");
    private final DatePicker from = Ui.datePicker(LocalDate.now().minusDays(29));
    private final DatePicker to = Ui.datePicker(LocalDate.now());
    private final ListView<Department> departments = new ListView<>();
    private final Label header = Ui.details("");
    private final TableView<Map.Entry<String, Double>> figures = new TableView<>();
    private final BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), new NumberAxis());
    private final Button drill = button("Show records behind the selected figure", this::drillDown);
    private final Button print = button("Print", () -> choosePrintOrExport(OutputOption.PRINT));
    private final Button pdf = button("Export PDF", () -> export("PDF"));
    private final Button csv = button("Export CSV", () -> export("CSV"));
    private ReportData data;

    public ReportsView(UserAccount user) {
        super("Reports", user);
    }

    @Override
    protected void bindController() {
        controller = new ReportController(currentUser);
    }

    @Override
    public void show() {
        departments.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        departments.setPrefHeight(110);
        TableColumn<Map.Entry<String, Double>, String> name = new TableColumn<>("Figure");
        name.setCellValueFactory(d -> new ReadOnlyStringWrapper(d.getValue().getKey()));
        TableColumn<Map.Entry<String, Double>, String> value = new TableColumn<>("Value");
        value.setCellValueFactory(d -> new ReadOnlyStringWrapper(OperationalReport.formatNumber(d.getValue().getValue())));
        TableColumn<Map.Entry<String, Double>, String> change = new TableColumn<>("Change vs previous period");
        change.setCellValueFactory(d -> new ReadOnlyStringWrapper(OperationalReport.formatChange(
                data == null ? null : data.getPreviousPeriodChange().get(d.getValue().getKey()))));
        figures.getColumns().add(name);
        figures.getColumns().add(value);
        figures.getColumns().add(change);
        figures.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        figures.setPrefHeight(250);
        Label empty = Ui.note("Choose a report and a period, then Generate");
        figures.setPlaceholder(empty);
        figures.setRowFactory(t -> {
            javafx.scene.control.TableRow<Map.Entry<String, Double>> row = new javafx.scene.control.TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    drillDown();
                }
            });
            return row;
        });
        chart.setLegendVisible(false);
        chart.setAnimated(false);
        chart.setPrefHeight(280);
        chart.setVisible(false);
        chart.setManaged(false);
        GridPane selection = Ui.form();
        Ui.row(selection, "Report", definitions);
        Ui.row(selection, "Period", Ui.bar(from, new Label("to"), to));
        Ui.row(selection, "Departments", departments);
        selection.add(Ui.note("Leave all departments unselected to include every department. Ctrl+click selects several."), 1, 3);
        setContent(Ui.section("Report", selection, Ui.bar(primary("Generate", () -> selectReportAndFilters(
                        definitions.getValue() == null ? null : definitions.getValue().getReportType(),
                        new DateRange(from.getValue(), to.getValue()),
                        new ArrayList<>(departments.getSelectionModel().getSelectedItems()))))),
                Ui.section("Result", header, figures, Ui.bar(drill, print, pdf, csv), chart));
        setOutputEnabled(false);
        openReportsModule();
    }

    private void setOutputEnabled(boolean enabled) {
        for (Button b : new Button[] {drill, print, pdf, csv}) {
            b.setDisable(!enabled);
        }
        header.setVisible(enabled);
        header.setManaged(enabled);
    }

    public void openReportsModule() {
        attempt(() -> {
            definitions.getItems().setAll(controller.openReportsModule());
            departments.getItems().setAll(controller.getDepartments());
        });
    }

    public void selectReportAndFilters(ReportType reportType, DateRange reportingPeriod, List<Department> departments) {
        if (reportType == null) {
            showError("Choose a report.");
            return;
        }
        attempt(() -> {
            OperationalReport report = controller.selectReportAndFilters(reportType, reportingPeriod, departments);
            data = report.getData();
            header.setText(report.getDefinition().getReportName() + "   |   " + Ui.fmt(report.getPeriodStart()) + " to "
                    + Ui.fmt(report.getPeriodEnd()) + "   |   " + report.describeFilters());
            figures.getItems().setAll(data.getKeyFigures().entrySet());
            chart.getData().clear();
            chart.setTitle(data.getBreakdownTitle());
            XYChart.Series<String, Number> series = new XYChart.Series<>();
            data.getDepartmentBreakdown().forEach((k, v) -> series.getData().add(new XYChart.Data<>(k, v)));
            chart.getData().add(series);
            boolean hasBreakdown = !data.getDepartmentBreakdown().isEmpty();
            chart.setVisible(hasBreakdown);
            chart.setManaged(hasBreakdown);
            setOutputEnabled(true);
        });
    }

    private void drillDown() {
        Map.Entry<String, Double> selected = figures.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Select a figure in the table first.");
        } else {
            reviewReportAndOptionallyDrillDown(selected.getKey());
        }
    }

    /** Records behind the figure, read-only, in a separate window. Returns how many there are. */
    @SuppressWarnings("unchecked")
    public int reviewReportAndOptionallyDrillDown(String figure) {
        List<Object> records = controller.reviewReportAndOptionallyDrillDown(figure);
        TableView<Map<String, Object>> table = new TableView<>();
        table.setPlaceholder(Ui.note("No records in this period"));
        if (!records.isEmpty()) {
            for (String column : ((Map<String, Object>) records.get(0)).keySet()) {
                TableColumn<Map<String, Object>, String> c = new TableColumn<>(column);
                c.setCellValueFactory(d -> new ReadOnlyStringWrapper(Ui.fmt(d.getValue().get(column))));
                table.getColumns().add(c);
            }
            for (Object row : records) {
                table.getItems().add((Map<String, Object>) row);
            }
        }
        table.setPrefSize(920, 460);
        if (!Boolean.getBoolean("optima.sync")) {
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.setTitle(figure);
            dialog.setHeaderText(figure + ": " + records.size() + " record(s) (read-only)");
            dialog.getDialogPane().setContent(table);
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.setResizable(true);
            dialog.showAndWait();
        }
        return records.size();
    }

    public void choosePrintOrExport(OutputOption option) {
        attempt(() -> {
            OperationResult result = controller.choosePrintOrExport(option);
            displayResult(result);
            if (result.isSuccess() && option == OutputOption.PRINT) {
                ok("The report (" + result.get("pages") + " page(s)) was sent to the printer.");
            }
        });
    }

    private void export(String format) {
        if (controller.getReport() == null) {
            showError("Generate a report first.");
            return;
        }
        controller.choosePrintOrExport(OutputOption.EXPORT);
        FileChooser chooser = new FileChooser();
        chooser.setInitialFileName(controller.getReport().getDefinition().getReportName().replaceAll("[^A-Za-z0-9]+", "_")
                + "_" + controller.getReport().getPeriodEnd() + "." + format.toLowerCase());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(format + " file", "*." + format.toLowerCase()));
        File file = chooser.showSaveDialog(root.getScene().getWindow());
        if (file != null) {
            saveReportAsPDFOrCSV(format, file.getAbsolutePath());
        }
    }

    public void saveReportAsPDFOrCSV(String format, String location) {
        attempt(() -> {
            OperationResult result = controller.saveReportAsPDFOrCSV(format, location);
            displayResult(result);
            if (result.isSuccess()) {
                Ui.openFile((String) result.get("file"));
                ok("Saved as " + format + ": " + result.get("file"));
            }
        });
    }
}
