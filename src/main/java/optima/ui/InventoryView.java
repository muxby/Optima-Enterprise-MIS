package optima.ui;

import java.time.LocalDate;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import optima.controller.InventoryController;
import optima.model.StockItem;
import optima.model.StockMovement;
import optima.model.UserAccount;
import optima.model.enums.MovementType;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-12 Record Stock Movement. */
public class InventoryView extends BaseView {
    private InventoryController controller;
    private final TableView<StockItem> catalogue = new Ui.Cols<StockItem>()
            .add("Code", StockItem::getItemCode)
            .add("Item", StockItem::getItemName)
            .add("Category", StockItem::getCategory)
            .add("On hand", StockItem::getQuantityOnHand)
            .add("Unit", StockItem::getUnitOfMeasure)
            .add("Reorder at", StockItem::getReorderLevel)
            .add("Stock", s -> s.isAtOrBelowReorderLevel() ? "Low" : "OK").build("No stock items");
    private final TextField search = new TextField();
    private final Label selected = Ui.details("Select an item in the catalogue.");
    private final ComboBox<MovementType> type = Ui.combo("Select movement");
    private final TextField quantity = new TextField();
    private final DatePicker date = Ui.datePicker(LocalDate.now());
    private final Label referenceLabel = new Label("Reference");
    private final TextField reference = new TextField();
    private final TableView<StockMovement> movements = new Ui.Cols<StockMovement>()
            .add("Date", StockMovement::getEntryDate)
            .add("Movement", StockMovement::getMovementType)
            .add("Quantity", StockMovement::getQuantity)
            .add("Balance after", m -> m.getBalanceAfter() == null ? "" : m.getBalanceAfter().toBigInteger())
            .add("Invoice / recipient / reason", m -> m.getSupplierInvoice() != null ? m.getSupplierInvoice()
                    : m.getAdjustmentReason() != null ? m.getAdjustmentReason() : m.getRemarks())
            .add("By", m -> m.getRecordedBy()).build("No movements for this item yet");
    private boolean validated;

    public InventoryView(UserAccount user) {
        super("Inventory", user);
    }

    @Override
    protected void bindController() {
        controller = new InventoryController(currentUser);
    }

    @Override
    public void show() {
        search.setPromptText("Item code or name");
        quantity.setPromptText("Number of units");
        movements.setPrefHeight(160);
        referenceLabel.getStyleClass().add("form-label");
        catalogue.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(StockItem item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("row-warn");
                if (!empty && item != null && item.isAtOrBelowReorderLevel()) {
                    getStyleClass().add("row-warn");
                }
            }
        });
        catalogue.getSelectionModel().selectedItemProperty().addListener((o, old, s) -> {
            if (s != null) {
                clearMessage();
                selectItem(s.getItemCode());
            }
        });
        type.getItems().setAll(MovementType.values());
        type.setOnAction(e -> {
            if (type.getValue() != null) {
                selectMovementType(type.getValue());
            }
        });
        GridPane form = Ui.form();
        Ui.row(form, "Movement", type);
        Ui.row(form, "Quantity", quantity);
        Ui.row(form, "Date", date);
        form.add(referenceLabel, 0, 3);
        form.add(reference, 1, 3);
        reference.setPrefWidth(340);
        setContent(Ui.section("Stock catalogue", Ui.bar(search, button("Find", () -> selectItem(search.getText()))), catalogue),
                Ui.section("Record a movement", selected, form, Ui.note("Adjustment: use a positive number to add units "
                        + "and a negative number to remove them."), Ui.bar(primary("Record movement", this::record))),
                Ui.section("Recent movements of the selected item", movements));
        openInventoryAndChooseRecordStockMovement();
    }

    public void openInventoryAndChooseRecordStockMovement() {
        attempt(() -> catalogue.getItems().setAll(controller.openInventoryAndChooseRecordStockMovement()));
    }

    public void selectItem(String itemCodeOrName) {
        attempt(() -> {
            StockItem item = controller.selectItem(itemCodeOrName);
            if (item == null) {
                selected.setText("Select an item in the catalogue.");
                movements.getItems().clear();
                showError("No item matches \"" + itemCodeOrName.trim() + "\".");
                return;
            }
            selected.setText(item.getItemName() + " (" + item.getItemCode() + ")   On hand: " + item.getQuantityOnHand()
                    + " " + item.getUnitOfMeasure() + "   Reorder at: " + item.getReorderLevel());
            movements.getItems().setAll(controller.getRecentMovements());
            if (type.getValue() != null) {
                selectMovementType(type.getValue());
            }
            validated = false;
        });
    }

    public void selectMovementType(MovementType type) {
        attempt(() -> {
            FormData form = controller.selectMovementType(type);
            referenceLabel.setText(String.valueOf(form.get("referenceLabel").get(0)));
            validated = false;
        });
    }

    private void record() {
        StockItem item = controller.getItem();
        if (item == null) {
            showError("Select an item in the catalogue first.");
            return;
        }
        if (type.getValue() == null) {
            showError("Select the type of movement.");
            return;
        }
        int qty = Ui.integer(quantity.getText(), 0);
        enterMovementDetails(qty, date.getValue(), reference.getText());
        if (validated && confirm("Record " + Ui.fmt(type.getValue()).toLowerCase() + " of " + qty + " "
                + item.getUnitOfMeasure() + "?", item.getItemName() + ": " + item.getQuantityOnHand() + " now, "
                + controller.getPreviewQuantity() + " after this movement.")) {
            confirmMovement();
        }
    }

    public void enterMovementDetails(int quantity, LocalDate date, String reference) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterMovementDetails(quantity, date, reference);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmMovement() {
        attempt(() -> {
            OperationResult result = controller.confirmMovement();
            if (!result.isSuccess()) {
                displayResult(result);
                return;
            }
            quantity.clear();
            reference.clear();
            openInventoryAndChooseRecordStockMovement();
            selectItem(result.getReference());
            boolean low = Boolean.TRUE.equals(result.get("lowStock"));
            ok("Movement recorded. On hand now: " + result.get("newQuantity")
                    + (low ? ". The item is at or below its reorder level - reorder it." : "."));
        });
    }
}
