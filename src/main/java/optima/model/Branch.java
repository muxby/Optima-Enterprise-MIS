package optima.model;

import java.util.ArrayList;
import java.util.List;

public class Branch {
    private String branchId;
    private String branchName;
    private String city;
    private String status = "Active";
    private final List<Department> departments = new ArrayList<>();

    public Branch(String branchId, String branchName) {
        this.branchId = branchId;
        this.branchName = branchName;
    }

    @Override
    public String toString() {
        return branchName;
    }

    public String getBranchId() { return branchId; } public void setBranchId(String v) { this.branchId = v; }
    public String getBranchName() { return branchName; } public void setBranchName(String v) { this.branchName = v; }
    public String getCity() { return city; } public void setCity(String v) { this.city = v; }
    public String getStatus() { return status; } public void setStatus(String v) { this.status = v; }
    public List<Department> getDepartments() { return departments; }
}
