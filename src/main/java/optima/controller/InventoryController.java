package optima.controller;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.StockDAO;
import optima.model.StockItem;
import optima.model.StockMovement;
import optima.model.UserAccount;
import optima.model.enums.MovementType;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** GRASP Controller for UC-12 Record Stock Movement. */
public class InventoryController extends UseCaseController {
    private final StockDAO stockDAO = new StockDAO();
    private StockItem item;
    private MovementType type;
    private int quantity;
    private LocalDate date;
    private String reference;
    private boolean validated;
    private int previewQuantity;

    public InventoryController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<StockItem> openInventoryAndChooseRecordStockMovement() {
        requirePermission(Modules.INVENTORY, Modules.VIEW);
        List<StockItem> items = stockDAO.findCatalogue(null);
        for (StockItem each : items) {
            each.isAtOrBelowReorderLevel(); // the view highlights the low-stock items
        }
        return items;
    }

    public StockItem selectItem(String itemCodeOrName) {
        requirePermission(Modules.INVENTORY, Modules.VIEW);
        validated = false;
        item = stockDAO.findByCodeOrName(itemCodeOrName);
        if (item == null) {
            reportNotFound();
        }
        return item;
    }

    public List<StockMovement> getRecentMovements() {
        return item == null ? List.of() : stockDAO.findMovements(item, 15);
    }

    public FormData selectMovementType(MovementType type) {
        requirePermission(Modules.INVENTORY, Modules.CREATE);
        this.type = type;
        this.validated = false;
        FormData form = new FormData();
        String label = type == MovementType.STOCK_IN ? "Supplier invoice no."
                : type == MovementType.STOCK_OUT ? "Recipient (department / employee)" : "Adjustment reason";
        form.put("referenceLabel", List.of(label));
        return form;
    }

    public ValidationResult enterMovementDetails(int quantity, LocalDate date, String reference) {
        requirePermission(Modules.INVENTORY, Modules.CREATE);
        validated = false;
        if (item == null || type == null) {
            ValidationResult missing = new ValidationResult();
            missing.addError("item", "Select an item and a movement type first.");
            flagInvalidFields(missing);
            return missing;
        }
        ValidationResult result = item.validateMovement(type, quantity, date);
        if (blank(reference)) {
            result.addError("reference", type == MovementType.STOCK_IN ? "The supplier invoice number is required."
                    : type == MovementType.STOCK_OUT ? "The recipient is required." : "An adjustment reason is required.");
        }
        if (result.isValid()) {
            this.quantity = quantity;
            this.date = date;
            this.reference = reference.trim();
            this.previewQuantity = item.previewQuantity(type, quantity);
            this.validated = true;
        } else {
            flagInvalidFields(result);
        }
        return result;
    }

    /** Resulting on-hand quantity shown for confirmation. */
    public int getPreviewQuantity() {
        return previewQuantity;
    }

    public OperationResult confirmMovement() {
        requirePermission(Modules.INVENTORY, Modules.CREATE);
        if (!validated || item == null) {
            return OperationResult.fail("Enter and validate the movement details first.");
        }
        StockItem locked;
        tx.begin();
        try {
            locked = stockDAO.lockItem(item.getItemCode());
            ValidationResult recheck = locked == null ? null : locked.validateMovement(type, quantity, date);
            if (recheck == null || !recheck.isValid()) {
                tx.rollback(); // ext. 9a: the stock changed since it was validated
                validated = false;
                item = stockDAO.findByCodeOrName(item.getItemCode());
                return OperationResult.fail("The stock level changed in the meantime"
                        + (recheck == null ? "." : ": " + recheck) + " Enter the movement again.");
            }
            StockMovement mov = locked.recordMovement(type, quantity, reference, currentUser);
            mov.setEntryDate(date);
            stockDAO.saveMovement(mov);
            stockDAO.update(locked);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        validated = false;
        String itemCode = locked.getItemCode();
        audit.record(currentUser, "STOCK_MOVEMENT", "StockItem", itemCode, type + " " + quantity);
        boolean low = locked.isAtOrBelowReorderLevel();
        if (low) {
            notifier.notifyRole("Admin Manager", "Low stock: " + locked.getItemName() + " has " + locked.getQuantityOnHand()
                    + " " + locked.getUnitOfMeasure() + " left (reorder level " + locked.getReorderLevel() + ").", itemCode);
        }
        item = stockDAO.findByCodeOrName(itemCode);
        Map<String, Object> data = new HashMap<>();
        data.put("newQuantity", locked.getQuantityOnHand());
        data.put("lowStock", low);
        return OperationResult.ok(itemCode, data);
    }

    public StockItem getItem() {
        return item;
    }
}
