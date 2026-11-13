package optima.model;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import optima.adapter.PrintDocument;
import optima.adapter.Printable;

public class AssetAllocation implements Printable {
    private String allocationId;
    private LocalDate allocationDate;
    private String allocationType;
    private LocalDate expectedReturnDate;
    private LocalDate returnDate;
    private String conditionAtIssue;
    private String conditionAtReturn;
    private String remarks;
    private Asset asset;
    private Employee employee;

    /** details keys: date, type, expectedReturnDate, conditionAtIssue, remarks. */
    public AssetAllocation(Asset asset, Employee emp, Map<String, Object> details) {
        this.allocationId = "ALC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        this.asset = asset;
        this.employee = emp;
        this.allocationDate = (LocalDate) details.get("date");
        this.allocationType = (String) details.get("type");
        this.expectedReturnDate = (LocalDate) details.get("expectedReturnDate");
        this.conditionAtIssue = (String) details.get("conditionAtIssue");
        this.remarks = (String) details.get("remarks");
    }

    @Override
    public PrintDocument toPrintDocument() {
        StringBuilder b = new StringBuilder();
        b.append("ASSET HAND-OVER RECEIPT\n\n");
        b.append("Allocation No : ").append(allocationId).append('\n');
        b.append("Date          : ").append(allocationDate).append('\n');
        b.append("Type          : ").append(allocationType).append('\n');
        if (expectedReturnDate != null) {
            b.append("Expected back : ").append(expectedReturnDate).append('\n');
        }
        b.append('\n');
        b.append("Asset tag     : ").append(asset.getAssetTag()).append('\n');
        b.append("Category      : ").append(asset.getCategory()).append('\n');
        b.append("Make / Model  : ").append(asset.getMake()).append(' ').append(asset.getModel()).append('\n');
        b.append("Serial number : ").append(asset.getSerialNumber()).append('\n');
        b.append("Condition     : ").append(conditionAtIssue).append('\n');
        b.append('\n');
        b.append("Issued to     : ").append(employee.getFullName()).append(" (").append(employee.getEmployeeId()).append(")\n");
        if (employee.getDepartment() != null) {
            b.append("Department    : ").append(employee.getDepartment().getDepartmentName()).append('\n');
        }
        b.append("Remarks       : ").append(remarks == null ? "-" : remarks).append("\n\n\n");
        b.append("Employee signature: ______________________     IT Manager signature: ______________________\n");
        return new PrintDocument("Asset Hand-over Receipt " + allocationId, b.toString());
    }

    public void close(LocalDate returnDate, String condition) {
        this.returnDate = returnDate;
        this.conditionAtReturn = condition;
    }

    public boolean isOpen() {
        return returnDate == null;
    }

    public String getAllocationId() { return allocationId; } public void setAllocationId(String v) { this.allocationId = v; }
    public LocalDate getAllocationDate() { return allocationDate; } public void setAllocationDate(LocalDate v) { this.allocationDate = v; }
    public String getAllocationType() { return allocationType; } public void setAllocationType(String v) { this.allocationType = v; }
    public LocalDate getExpectedReturnDate() { return expectedReturnDate; } public void setExpectedReturnDate(LocalDate v) { this.expectedReturnDate = v; }
    public LocalDate getReturnDate() { return returnDate; } public void setReturnDate(LocalDate v) { this.returnDate = v; }
    public String getConditionAtIssue() { return conditionAtIssue; } public void setConditionAtIssue(String v) { this.conditionAtIssue = v; }
    public String getConditionAtReturn() { return conditionAtReturn; } public void setConditionAtReturn(String v) { this.conditionAtReturn = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public Asset getAsset() { return asset; } public void setAsset(Asset v) { this.asset = v; }
    public Employee getEmployee() { return employee; } public void setEmployee(Employee v) { this.employee = v; }
}
