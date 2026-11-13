package optima.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import optima.model.enums.MovementType;
import optima.service.ValidationResult;

/** GRASP Information Expert + Creator: knows on-hand quantity and reorder level, creates its movements. */
public class StockItem {
    private String itemCode;
    private String itemName;
    private String category;
    private String unitOfMeasure;
    private int quantityOnHand;
    private int reorderLevel;
    private boolean isActive = true;
    private Department department;
    private final List<StockMovement> movements = new ArrayList<>();

    public StockItem(String itemCode, String itemName) {
        this.itemCode = itemCode;
        this.itemName = itemName;
    }

    public ValidationResult validateMovement(MovementType type, int quantity, LocalDate date) {
        ValidationResult result = new ValidationResult();
        if (!isActive) {
            result.addError("item", "This item is no longer active.");
        }
        if (type == null) {
            result.addError("type", "Select a movement type.");
            return result;
        }
        if (type == MovementType.ADJUSTMENT) {
            if (quantity == 0) {
                result.addError("quantity", "Adjustment quantity cannot be zero (use a negative number to reduce stock).");
            } else if (quantityOnHand + quantity < 0) {
                result.addError("quantity", "Adjustment would make the on-hand quantity negative.");
            }
        } else if (quantity <= 0) {
            result.addError("quantity", "Quantity must be a positive whole number.");
        } else if (type == MovementType.STOCK_OUT && quantity > quantityOnHand) {
            result.addError("quantity", "Only " + quantityOnHand + " " + unitOfMeasure + " on hand.");
        }
        if (date == null) {
            result.addError("date", "Movement date is required.");
        } else if (date.isAfter(LocalDate.now())) {
            result.addError("date", "Movement date cannot be in the future.");
        }
        return result;
    }

    public int previewQuantity(MovementType type, int quantity) {
        return type == MovementType.STOCK_OUT ? quantityOnHand - quantity : quantityOnHand + quantity;
    }

    public StockMovement recordMovement(MovementType type, int quantity, String reference, UserAccount user) {
        if (previewQuantity(type, quantity) < 0) {
            throw new IllegalStateException("Movement would make the on-hand quantity negative.");
        }
        StockMovement mov = new StockMovement(type, quantity, reference, user);
        applyQuantity(type, quantity);
        mov.setItem(this);
        mov.setBalanceAfter(BigDecimal.valueOf(quantityOnHand));
        movements.add(mov);
        return mov;
    }

    private void applyQuantity(MovementType type, int quantity) {
        quantityOnHand = previewQuantity(type, quantity);
    }

    public boolean isAtOrBelowReorderLevel() {
        return quantityOnHand <= reorderLevel;
    }

    @Override
    public String toString() {
        return itemCode + " - " + itemName;
    }

    public String getItemCode() { return itemCode; } public void setItemCode(String v) { this.itemCode = v; }
    public String getItemName() { return itemName; } public void setItemName(String v) { this.itemName = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public String getUnitOfMeasure() { return unitOfMeasure; } public void setUnitOfMeasure(String v) { this.unitOfMeasure = v; }
    public int getQuantityOnHand() { return quantityOnHand; } public void setQuantityOnHand(int v) { this.quantityOnHand = v; }
    public int getReorderLevel() { return reorderLevel; } public void setReorderLevel(int v) { this.reorderLevel = v; }
    public boolean isActive() { return isActive; } public void setActive(boolean v) { this.isActive = v; }
    public Department getDepartment() { return department; } public void setDepartment(Department v) { this.department = v; }
    public List<StockMovement> getMovements() { return movements; }
}
