package optima.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import optima.model.enums.EmploymentStatus;

/**
 * GRASP Creator: an employee composes its EmploymentHistory and creates its UserAccount,
 * Requests and Claims. Information Expert: isActive(), getHeldAssets().
 */
public class Employee {
    private String employeeId;
    private String fullName;
    private String cnic;
    private LocalDate dateOfBirth;
    private String contactNumber;
    private String address;
    private String emergencyContact;
    private LocalDate joiningDate;
    private String employmentType;
    private EmploymentStatus employmentStatus = EmploymentStatus.PROBATION;
    private String biometricId;
    private String exitClearance;

    private Department department;
    private Designation designation;
    private Employee manager;
    private Branch branch;
    private UserAccount account;
    private final List<EmploymentHistory> history = new ArrayList<>();
    private final List<Attendance> attendance = new ArrayList<>();
    private final List<AssetAllocation> heldAssets = new ArrayList<>();

    /** Lightweight reference used when another record only needs to name the employee. */
    public Employee(String employeeId, String fullName) {
        this.employeeId = employeeId;
        this.fullName = fullName;
    }

    public Employee(String employeeId, Map<String, Object> personal, Map<String, Object> employment) {
        this.employeeId = employeeId;
        this.fullName = (String) personal.get("fullName");
        this.cnic = (String) personal.get("cnic");
        this.dateOfBirth = (LocalDate) personal.get("dateOfBirth");
        this.contactNumber = (String) personal.get("contactNumber");
        this.address = (String) personal.get("address");
        this.emergencyContact = (String) personal.get("emergencyContact");
        this.department = (Department) employment.get("department");
        this.designation = (Designation) employment.get("designation");
        this.manager = (Employee) employment.get("manager");
        this.branch = (Branch) employment.get("branch");
        this.joiningDate = (LocalDate) employment.get("joiningDate");
        this.employmentType = (String) employment.get("employmentType");
        this.biometricId = (String) employment.get("biometricId");
        Object status = employment.get("employmentStatus");
        if (status != null) {
            this.employmentStatus = (EmploymentStatus) status;
        }
    }

    public boolean isActive() {
        return employmentStatus != EmploymentStatus.EXITED;
    }

    /** Assets currently in this employee's custody (allocations that are not yet returned). */
    public List<AssetAllocation> getHeldAssets() {
        return heldAssets;
    }

    public EmploymentHistory addHistory(String changeType, String remarks) {
        LocalDate effective = "Onboarded".equals(changeType) && joiningDate != null ? joiningDate : LocalDate.now();
        EmploymentHistory h = new EmploymentHistory(changeType, effective);
        h.setRemarks(remarks);
        h.setNewDepartment(department);
        h.setNewDesignation(designation);
        history.add(h);
        return h;
    }

    public UserAccount createAccount(String username, Role role, Department department) {
        UserAccount acc = new UserAccount(username, role, department);
        acc.setEmployee(this);
        this.account = acc;
        return acc;
    }

    public Request raiseRequest(String ticketNumber, String type, String category, String details,
                                Department departmentTag) {
        Request r = new Request(ticketNumber, details, departmentTag);
        r.setRequestType(type);
        r.setCategory(category);
        r.setRequester(this);
        return r;
    }

    public ReimbursementClaim prepareClaim(String category, LocalDate date, BigDecimal amount, String description) {
        ReimbursementClaim c = new ReimbursementClaim(category, date, amount, description);
        c.setRequester(this);
        c.setDepartment(department);
        return c;
    }

    @Override
    public String toString() {
        return fullName + " (" + employeeId + ")";
    }

    public String getEmployeeId() { return employeeId; } public void setEmployeeId(String v) { this.employeeId = v; }
    public String getFullName() { return fullName; } public void setFullName(String v) { this.fullName = v; }
    public String getCnic() { return cnic; } public void setCnic(String v) { this.cnic = v; }
    public LocalDate getDateOfBirth() { return dateOfBirth; } public void setDateOfBirth(LocalDate v) { this.dateOfBirth = v; }
    public String getContactNumber() { return contactNumber; } public void setContactNumber(String v) { this.contactNumber = v; }
    public String getAddress() { return address; } public void setAddress(String v) { this.address = v; }
    public String getEmergencyContact() { return emergencyContact; } public void setEmergencyContact(String v) { this.emergencyContact = v; }
    public LocalDate getJoiningDate() { return joiningDate; } public void setJoiningDate(LocalDate v) { this.joiningDate = v; }
    public String getEmploymentType() { return employmentType; } public void setEmploymentType(String v) { this.employmentType = v; }
    public EmploymentStatus getEmploymentStatus() { return employmentStatus; } public void setEmploymentStatus(EmploymentStatus v) { this.employmentStatus = v; }
    public String getBiometricId() { return biometricId; } public void setBiometricId(String v) { this.biometricId = v; }
    public String getExitClearance() { return exitClearance; } public void setExitClearance(String v) { this.exitClearance = v; }
    public Department getDepartment() { return department; } public void setDepartment(Department v) { this.department = v; }
    public Designation getDesignation() { return designation; } public void setDesignation(Designation v) { this.designation = v; }
    public Employee getManager() { return manager; } public void setManager(Employee v) { this.manager = v; }
    public Branch getBranch() { return branch; } public void setBranch(Branch v) { this.branch = v; }
    public UserAccount getAccount() { return account; } public void setAccount(UserAccount v) { this.account = v; }
    public List<EmploymentHistory> getHistory() { return history; }
    public List<Attendance> getAttendance() { return attendance; }
}
