package optima.model;

import java.util.UUID;

import optima.model.enums.MovementType;

public class StockMovement extends LedgerEntry {
    private MovementType movementType;
    private int quantity;
    private String supplierInvoice;
    private String adjustmentReason;
    private StockItem item;

    /** reference is the supplier invoice (stock in), the recipient (stock out) or the reason (adjustment). */
    public StockMovement(MovementType type, int quantity, String reference, UserAccount user) {
        this.entryId = "MOV-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        this.movementType = type;
        this.quantity = quantity;
        this.recordedBy = user;
        switch (type) {
            case STOCK_IN:
                this.supplierInvoice = reference;
                break;
            case STOCK_OUT:
                this.remarks = "Issued to: " + reference;
                break;
            default:
                this.adjustmentReason = reference;
        }
    }

    @Override
    public String describe() {
        return movementType + " " + quantity + (item == null ? "" : " x " + item.getItemName());
    }

    public MovementType getMovementType() { return movementType; } public void setMovementType(MovementType v) { this.movementType = v; }
    public int getQuantity() { return quantity; } public void setQuantity(int v) { this.quantity = v; }
    public String getSupplierInvoice() { return supplierInvoice; } public void setSupplierInvoice(String v) { this.supplierInvoice = v; }
    public String getAdjustmentReason() { return adjustmentReason; } public void setAdjustmentReason(String v) { this.adjustmentReason = v; }
    public StockItem getItem() { return item; } public void setItem(StockItem v) { this.item = v; }
}
