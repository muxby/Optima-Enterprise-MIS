package optima.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import optima.model.enums.AssetStatus;

/** GRASP Creator + Information Expert: creates its allocations and history and knows its availability. */
public class Asset {
    private String assetTag;
    private String category;
    private String make;
    private String model;
    private String serialNumber;
    private LocalDate purchaseDate;
    private BigDecimal purchaseCost;
    private LocalDate warrantyExpiry;
    private String condition;
    private AssetStatus assetStatus = AssetStatus.AVAILABLE;
    private String location;
    private final List<AssetAllocation> allocations = new ArrayList<>();
    private final List<AssetHistory> history = new ArrayList<>();

    public Asset(String assetTag) {
        this.assetTag = assetTag;
    }

    public boolean isAvailable() {
        return assetStatus == AssetStatus.AVAILABLE;
    }

    public AssetAllocation allocateTo(Employee emp, Map<String, Object> details) {
        if (!isAvailable()) {
            throw new IllegalStateException("Asset " + assetTag + " is not available for allocation.");
        }
        AssetAllocation alloc = new AssetAllocation(this, emp, details);
        allocations.add(alloc);
        AssetHistory h = addHistory("Allocated", AssetStatus.AVAILABLE, AssetStatus.ALLOCATED);
        h.setRemarks("Allocated to " + emp.getFullName() + " (" + emp.getEmployeeId() + ")");
        this.assetStatus = AssetStatus.ALLOCATED;
        this.condition = alloc.getConditionAtIssue();
        return alloc;
    }

    /** Takes the asset back from its custodian: closes the allocation and makes the asset available again. */
    public AssetHistory returnFrom(AssetAllocation alloc, LocalDate returnDate, String condition) {
        if (assetStatus != AssetStatus.ALLOCATED || !alloc.isOpen()) {
            throw new IllegalStateException("Asset " + assetTag + " is not out on this allocation.");
        }
        alloc.close(returnDate, condition);
        AssetHistory h = addHistory("Returned", AssetStatus.ALLOCATED, AssetStatus.AVAILABLE);
        h.setRemarks("Returned by " + alloc.getEmployee().getFullName() + " (" + condition + ")");
        this.assetStatus = AssetStatus.AVAILABLE;
        this.condition = condition;
        return h;
    }

    private AssetHistory addHistory(String eventType, AssetStatus oldStatus, AssetStatus newStatus) {
        AssetHistory h = new AssetHistory(eventType, oldStatus, newStatus);
        h.setAsset(this);
        history.add(h);
        return h;
    }

    /** The most recent history entry (the one created by the last state change). */
    public AssetHistory getLatestHistory() {
        return history.isEmpty() ? null : history.get(history.size() - 1);
    }

    /** The employee who currently holds the asset, or null. */
    public Employee getCustodian() {
        return allocations.stream().filter(AssetAllocation::isOpen).map(AssetAllocation::getEmployee)
                .findFirst().orElse(null);
    }

    public String getMakeModel() {
        return (make == null ? "" : make) + " " + (model == null ? "" : model);
    }

    public String getAssetTag() { return assetTag; } public void setAssetTag(String v) { this.assetTag = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public String getMake() { return make; } public void setMake(String v) { this.make = v; }
    public String getModel() { return model; } public void setModel(String v) { this.model = v; }
    public String getSerialNumber() { return serialNumber; } public void setSerialNumber(String v) { this.serialNumber = v; }
    public LocalDate getPurchaseDate() { return purchaseDate; } public void setPurchaseDate(LocalDate v) { this.purchaseDate = v; }
    public BigDecimal getPurchaseCost() { return purchaseCost; } public void setPurchaseCost(BigDecimal v) { this.purchaseCost = v; }
    public LocalDate getWarrantyExpiry() { return warrantyExpiry; } public void setWarrantyExpiry(LocalDate v) { this.warrantyExpiry = v; }
    public String getCondition() { return condition; } public void setCondition(String v) { this.condition = v; }
    public AssetStatus getAssetStatus() { return assetStatus; } public void setAssetStatus(AssetStatus v) { this.assetStatus = v; }
    public String getLocation() { return location; } public void setLocation(String v) { this.location = v; }
    public List<AssetAllocation> getAllocations() { return allocations; }
    public List<AssetHistory> getHistory() { return history; }
}
