package optima.ui;

import java.time.LocalDate;
import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import optima.controller.AssetAllocationController;
import optima.model.Asset;
import optima.model.AssetAllocation;
import optima.model.Employee;
import optima.model.UserAccount;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-05 Allocate IT Asset. */
public class AssetAllocationView extends BaseView {
    private AssetAllocationController controller;
    private final TableView<Asset> assets = new Ui.Cols<Asset>()
            .add("Asset tag", Asset::getAssetTag)
            .add("Category", Asset::getCategory)
            .add("Make / model", Asset::getMakeModel)
            .add("Serial number", Asset::getSerialNumber)
            .add("Condition", Asset::getCondition)
            .add("Status", Asset::getAssetStatus)
            .add("Location", Asset::getLocation).build();
    private final TableView<AssetAllocation> allocated = new Ui.Cols<AssetAllocation>()
            .add("Asset tag", a -> a.getAsset().getAssetTag())
            .add("Asset", a -> a.getAsset().getCategory() + " " + a.getAsset().getMakeModel())
            .add("Held by", a -> a.getEmployee().getFullName())
            .add("Since", AssetAllocation::getAllocationDate)
            .add("Type", AssetAllocation::getAllocationType)
            .add("Due back", AssetAllocation::getExpectedReturnDate).build("No assets are allocated at the moment");
    private final Label overdue = Ui.note("");
    private final TextField assetTag = new TextField();
    private final TextField serialNumber = new TextField();
    private final TextField category = new TextField();
    private final Label assetDetails = Ui.details("Click an asset in the register, or search for one.");
    private final TextField employeeQuery = new TextField();
    private final Label employeeDetails = Ui.details("Enter an employee ID or name and choose Find.");
    private final DatePicker date = Ui.datePicker(LocalDate.now());
    private final ComboBox<String> type = Ui.combo("Select type");
    private final DatePicker expectedReturn = Ui.datePicker(null);
    private final ComboBox<String> condition = Ui.combo("Select condition");
    private final TextField remarks = new TextField();
    private final ComboBox<String> returnCondition = Ui.combo("Condition at return");
    private boolean validated;

    public AssetAllocationView(UserAccount user) {
        super("IT Assets", user);
    }

    @Override
    protected void bindController() {
        controller = new AssetAllocationController(currentUser);
    }

    @Override
    public void show() {
        assetTag.setPromptText("Asset tag");
        serialNumber.setPromptText("Serial number");
        category.setPromptText("Category");
        employeeQuery.setPromptText("Employee ID or name");
        employeeQuery.setPrefWidth(240);
        assets.setPrefHeight(200);
        assets.getSelectionModel().selectedItemProperty().addListener((o, old, a) -> {
            if (a != null) {
                assetTag.setText(a.getAssetTag());
                serialNumber.clear();
                category.clear();
                clearMessage();
                searchAsset(a.getAssetTag(), null, null);
            }
        });
        expectedReturn.setDisable(true);
        type.setOnAction(e -> {
            boolean temporary = "Temporary".equals(type.getValue());
            expectedReturn.setDisable(!temporary);
            if (!temporary) {
                expectedReturn.setValue(null);
            }
        });
        GridPane form = Ui.form();
        Ui.row(form, "Allocation date", date);
        Ui.row(form, "Type", type);
        Ui.row(form, "Expected return date", expectedReturn);
        Ui.row(form, "Condition at issue", condition);
        Ui.row(form, "Remarks", remarks);
        VBox assetBox = Ui.section("1. Asset", Ui.bar(assetTag, serialNumber, category, button("Search",
                () -> searchAsset(assetTag.getText(), serialNumber.getText(), category.getText()))), assetDetails);
        VBox employeeBox = Ui.section("2. Recipient", Ui.bar(employeeQuery, button("Find",
                () -> selectRecipientEmployee(employeeQuery.getText()))), employeeDetails);
        HBox.setHgrow(assetBox, Priority.ALWAYS);
        HBox.setHgrow(employeeBox, Priority.ALWAYS);
        Tab allocate = new Tab("Allocate", new VBox(16, Ui.section("Asset register", overdue, assets),
                new HBox(16, assetBox, employeeBox),
                Ui.section("3. Allocation details", form, Ui.bar(primary("Allocate asset", this::allocate)))));
        allocated.setPrefHeight(420);
        Tab returns = new Tab("Returns", Ui.section("Assets currently allocated", allocated,
                Ui.bar(returnCondition, primary("Record return", this::recordReturn))));
        TabPane tabs = new TabPane(allocate, returns);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setContent(tabs);
        openAssetManagementAndChooseAllocate();
    }

    public void openAssetManagementAndChooseAllocate() {
        attempt(() -> {
            FormData options = controller.openAssetManagementAndChooseAllocate();
            List<Asset> all = options.list("assets");
            List<AssetAllocation> late = options.list("overdue");
            List<String> types = options.list("types");
            List<String> conditions = options.list("conditions");
            assets.getItems().setAll(all);
            type.getItems().setAll(types);
            condition.getItems().setAll(conditions);
            returnCondition.getItems().setAll(conditions);
            StringBuilder b = new StringBuilder(late.isEmpty() ? "" : "Overdue temporary allocations: ");
            for (AssetAllocation a : late) {
                b.append(a.getAsset().getAssetTag()).append(" with ").append(a.getEmployee().getFullName())
                        .append(" (due ").append(Ui.fmt(a.getExpectedReturnDate())).append(")   ");
            }
            overdue.setText(b.toString());
            overdue.setVisible(!late.isEmpty());
            overdue.setManaged(!late.isEmpty());
            assetTag.clear();
            serialNumber.clear();
            category.clear();
            employeeQuery.clear();
            assetDetails.setText("Click an asset in the register, or search for one.");
            employeeDetails.setText("Enter an employee ID or name and choose Find.");
            allocated.getItems().setAll(controller.listOpenAllocations());
            validated = false;
        });
    }

    public void searchAsset(String assetTag, String serialNumber, String category) {
        attempt(() -> {
            Asset a = controller.searchAsset(assetTag, serialNumber, category);
            if (a == null) {
                assetDetails.setText("No asset selected.");
                showError("No asset matches. Enter an asset tag, a serial number or a category.");
                return;
            }
            StringBuilder b = new StringBuilder(a.getAssetTag() + "  |  " + a.getCategory() + "  |  " + a.getMakeModel()
                    + "\nSerial " + a.getSerialNumber() + "  |  Condition: " + a.getCondition() + "  |  Status: "
                    + Ui.fmt(a.getAssetStatus()) + "\nPrevious allocations: " + (a.getAllocations().isEmpty() ? "none" : ""));
            for (AssetAllocation al : a.getAllocations()) {
                b.append("\n   ").append(Ui.fmt(al.getAllocationDate())).append("  ").append(al.getEmployee().getFullName())
                        .append("  ").append(al.getAllocationType())
                        .append(al.getReturnDate() == null ? "  (current)" : "  returned " + Ui.fmt(al.getReturnDate()));
            }
            assetDetails.setText(b.toString());
            condition.setValue(a.getCondition());
            if (!a.isAvailable()) {
                showError(controller.getLastMessage());
            }
        });
    }

    public void selectRecipientEmployee(String employeeIdOrName) {
        attempt(() -> {
            Employee e = controller.selectRecipientEmployee(employeeIdOrName);
            if (e == null) {
                employeeDetails.setText("No employee selected.");
                showError("No employee matches \"" + employeeIdOrName.trim() + "\".");
                return;
            }
            StringBuilder b = new StringBuilder(e.getFullName() + " (" + e.getEmployeeId() + ")\n" + e.getDepartment()
                    + "  |  " + (e.getDesignation() == null ? "-" : e.getDesignation().getTitle()) + "  |  "
                    + Ui.fmt(e.getEmploymentStatus()) + "\nAssets held: " + (e.getHeldAssets().isEmpty() ? "none" : ""));
            for (AssetAllocation al : e.getHeldAssets()) {
                b.append("\n   ").append(al.getAsset().getAssetTag()).append("  ").append(al.getAsset().getCategory())
                        .append("  ").append(al.getAsset().getMakeModel());
            }
            employeeDetails.setText(b.toString());
        });
    }

    /** Validates the details, shows the review step, saves, then produces the hand-over receipt. */
    private void allocate() {
        enterAllocationDetails(date.getValue(), type.getValue(), expectedReturn.getValue(), condition.getValue(),
                remarks.getText());
        if (validated && confirm("Allocate this asset?", assetDetails.getText().split("\n")[0] + "\nto "
                + employeeDetails.getText().split("\n")[0] + "\n" + type.getValue() + " from " + Ui.fmt(date.getValue())
                + (expectedReturn.getValue() == null ? "" : ", due back " + Ui.fmt(expectedReturn.getValue())))) {
            confirmAllocation();
        }
    }

    public void enterAllocationDetails(LocalDate date, String type, LocalDate expectedReturnDate, String conditionAtIssue,
                                       String remarks) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterAllocationDetails(date, type, expectedReturnDate, conditionAtIssue, remarks);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmAllocation() {
        attempt(() -> {
            OperationResult result = controller.confirmAllocation();
            if (!result.isSuccess()) {
                displayResult(result);
                return;
            }
            String custodian = String.valueOf(result.get("custodian"));
            OperationResult receipt = controller.produceHandoverReceipt(true);
            String file = (String) receipt.get("file");
            remarks.clear();
            expectedReturn.setValue(null);
            type.setValue(null);
            openAssetManagementAndChooseAllocate();
            if (Boolean.TRUE.equals(receipt.get("printed"))) {
                ok("Allocated to " + custodian + ". The hand-over receipt was sent to the printer for signature.");
            } else {
                Ui.openFile(file);
                ok("Allocated to " + custodian + ". The hand-over receipt was saved as PDF: " + file);
            }
        });
    }

    private void recordReturn() {
        AssetAllocation selected = allocated.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Select the allocation that is being returned.");
            return;
        }
        if (returnCondition.getValue() == null) {
            showError("Select the condition of the returned asset.");
            return;
        }
        if (confirm("Record the return of " + selected.getAsset().getAssetTag() + "?",
                "Returned by " + selected.getEmployee().getFullName() + " in " + returnCondition.getValue()
                        + " condition. The asset becomes available again.")) {
            OperationResult result = controller.returnAsset(selected.getAllocationId(), returnCondition.getValue());
            if (result.isSuccess()) {
                returnCondition.setValue(null);
                openAssetManagementAndChooseAllocate();
                ok("Asset " + result.getReference() + " was returned and is available again.");
            } else {
                displayResult(result);
            }
        }
    }
}
