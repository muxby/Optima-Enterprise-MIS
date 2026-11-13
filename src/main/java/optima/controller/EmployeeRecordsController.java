package optima.controller;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.adapter.BiometricDeviceAdapter;
import optima.adapter.IBiometricAdapter;
import optima.dao.EmployeeDAO;
import optima.model.Branch;
import optima.model.Department;
import optima.model.Designation;
import optima.model.Employee;
import optima.model.EmploymentHistory;
import optima.model.UserAccount;
import optima.model.enums.EmploymentStatus;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.SequenceGenerator;
import optima.service.ValidationResult;

/** GRASP Controller + Creator for UC-04 Manage Employee Records (onboarding). */
public class EmployeeRecordsController extends UseCaseController {
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final SequenceGenerator seq = new SequenceGenerator();
    private final UserAccessController uac;
    private final IBiometricAdapter bio = new BiometricDeviceAdapter();
    private final Map<String, Object> draft = new HashMap<>();
    private FormData form = new FormData();
    private ValidationResult validation = new ValidationResult();

    public EmployeeRecordsController(UserAccount currentUser) {
        super(currentUser);
        this.uac = new UserAccessController(currentUser);
    }

    public List<Employee> listEmployees() {
        requirePermission(Modules.EMPLOYEE_RECORDS, Modules.VIEW);
        return employeeDAO.findAll();
    }

    public FormData openEmployeeRecordsAndChooseOnboard() {
        requirePermission(Modules.EMPLOYEE_RECORDS, Modules.CREATE);
        draft.clear();
        form = employeeDAO.loadOnboardingOptions();
        return form;
    }

    public void enterPersonalDetails(String fullName, String cnic, LocalDate dateOfBirth, String contact, String address,
                                     String emergencyContact) {
        Map<String, Object> personal = new HashMap<>();
        personal.put("fullName", fullName == null ? null : fullName.trim());
        personal.put("cnic", cnic == null ? null : cnic.trim());
        personal.put("dateOfBirth", dateOfBirth);
        personal.put("contactNumber", contact == null ? null : contact.trim());
        personal.put("address", address);
        personal.put("emergencyContact", emergencyContact);
        draft.put("personal", personal);
        draft.remove("employeeId");
    }

    /** department is a department name; designation a designation ID; manager an employee ID (may be blank). */
    public ValidationResult enterEmploymentDetails(String department, String designation, String manager,
                                                   LocalDate joiningDate, String employmentType,
                                                   EmploymentStatus initialStatus, String biometricId) {
        requirePermission(Modules.EMPLOYEE_RECORDS, Modules.CREATE);
        Map<String, Object> employment = new HashMap<>();
        List<Department> departments = form.list("departments");
        List<Designation> designations = form.list("designations");
        List<Employee> managers = form.list("managers");
        Employee mgr = managers.stream().filter(m -> m.getEmployeeId().equalsIgnoreCase(String.valueOf(manager).trim()))
                .findFirst().orElse(null);
        employment.put("department", departments.stream().filter(d -> d.getDepartmentName().equalsIgnoreCase(
                String.valueOf(department).trim())).findFirst().orElse(null));
        employment.put("designation", designations.stream().filter(g -> g.getDesignationId().equalsIgnoreCase(
                String.valueOf(designation).trim())).findFirst().orElse(null));
        employment.put("manager", mgr);
        Branch branch = mgr != null ? mgr.getBranch()
                : currentUser.getEmployee() == null ? null : currentUser.getEmployee().getBranch();
        employment.put("branch", branch);
        employment.put("joiningDate", joiningDate);
        employment.put("employmentType", employmentType);
        employment.put("employmentStatus", initialStatus == null ? EmploymentStatus.PROBATION : initialStatus);
        employment.put("biometricId", biometricId == null ? null : biometricId.trim());
        draft.put("employment", employment);
        draft.remove("employeeId");

        validation = new ValidationResult();
        if (!draft.containsKey("personal")) {
            validation.addError("personal", "Enter the personal details first.");
            flagInvalidFields(validation);
            return validation;
        }
        validateFormats();
        Map<String, Object> personal = personalDetails();
        String cnic = (String) personal.get("cnic");
        if (!blank(cnic) && employeeDAO.existsByCnic(cnic)) {
            validation.addError("cnic", "An employee with this CNIC already exists.");
        }
        if (!blank(biometricId) && employeeDAO.existsByBiometricId(biometricId.trim())) {
            validation.addError("biometricId", "This biometric ID is already linked to another employee.");
        }
        if (validation.isValid()) {
            draft.put("employeeId", seq.nextId("EMP"));
        } else {
            flagInvalidFields(validation);
        }
        return validation;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> personalDetails() {
        return (Map<String, Object>) draft.get("personal");
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> employmentDetails() {
        return (Map<String, Object>) draft.get("employment");
    }

    /** The employee ID generated for the review summary, or null while the draft is invalid. */
    public String getGeneratedEmployeeId() {
        return (String) draft.get("employeeId");
    }

    /** Mandatory fields and formats; errors are collected in the current validation result. */
    private boolean validateFormats() {
        Map<String, Object> p = personalDetails();
        Map<String, Object> e = employmentDetails();
        String name = (String) p.get("fullName");
        String cnic = (String) p.get("cnic");
        String contact = (String) p.get("contactNumber");
        LocalDate dob = (LocalDate) p.get("dateOfBirth");
        LocalDate joining = (LocalDate) e.get("joiningDate");
        if (blank(name) || !name.matches("[\\p{L} .'-]{3,80}")) {
            validation.addError("fullName", "Enter the full name (letters only, at least 3 characters).");
        }
        if (blank(cnic) || !cnic.matches("\\d{5}-\\d{7}-\\d")) {
            validation.addError("cnic", "CNIC must have the format 12345-1234567-1.");
        }
        if (dob == null) {
            validation.addError("dateOfBirth", "Date of birth is required.");
        } else if (dob.isAfter(LocalDate.now().minusYears(18))) {
            validation.addError("dateOfBirth", "The employee must be at least 18 years old.");
        }
        if (blank(contact) || !contact.matches("[0-9+ -]{7,16}")) {
            validation.addError("contact", "Enter a valid contact number.");
        }
        if (blank((String) p.get("address"))) {
            validation.addError("address", "Address is required.");
        }
        if (blank((String) p.get("emergencyContact"))) {
            validation.addError("emergencyContact", "Emergency contact is required.");
        }
        if (e.get("department") == null) {
            validation.addError("department", "Select a department.");
        }
        if (e.get("designation") == null) {
            validation.addError("designation", "Select a designation.");
        }
        if (joining == null) {
            validation.addError("joiningDate", "Joining date is required.");
        } else if (joining.isAfter(LocalDate.now().plusMonths(3))) {
            validation.addError("joiningDate", "Joining date cannot be more than 3 months ahead.");
        }
        if (blank((String) e.get("employmentType"))) {
            validation.addError("employmentType", "Select an employment type.");
        }
        if (blank((String) e.get("biometricId"))) {
            validation.addError("biometricId", "Biometric ID is required.");
        }
        return validation.isValid();
    }

    public OperationResult confirmEmployeeRecord() {
        requirePermission(Modules.EMPLOYEE_RECORDS, Modules.CREATE);
        String employeeId = getGeneratedEmployeeId();
        if (employeeId == null) {
            return OperationResult.fail("Enter and validate the personal and employment details first.");
        }
        Employee emp = new Employee(employeeId, personalDetails(), employmentDetails());
        EmploymentHistory hist = emp.addHistory("Onboarded", "Onboarded by " + currentUser.getUsername());
        employeeDAO.saveWithHistory(emp, hist);

        Map<String, Object> data = new HashMap<>();
        data.put("employeeId", employeeId);
        try {
            UserAccount account = uac.provisionEmployeeAccount(emp);
            data.put("username", account.getUsername());
            data.put("temporaryPassword", uac.getLastTemporaryPassword());
        } catch (RuntimeException e) {
            // ext. 9a: the record is kept; the administrator is asked to create the account manually
            notifier.notifyRole("System Administrator", "Create an account manually for new employee "
                    + emp.getFullName() + " - automatic provisioning failed.", employeeId);
            data.put("accountError", e.getMessage());
        }
        boolean linked = bio.linkEmployee(emp.getBiometricId(), employeeId);
        data.put("biometricLinked", linked);
        notifier.notifyRole("IT Manager", "New joiner " + emp.getFullName() + " ("
                + emp.getDepartment().getDepartmentName() + ") joins on " + emp.getJoiningDate()
                + " - please prepare IT assets.", employeeId);
        audit.record(currentUser, "ONBOARD", "Employee", employeeId);
        draft.clear();
        return OperationResult.ok(employeeId, data);
    }
}
