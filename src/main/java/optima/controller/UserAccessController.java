package optima.controller;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.AuditLogDAO;
import optima.dao.DepartmentDAO;
import optima.dao.EmployeeDAO;
import optima.dao.RoleDAO;
import optima.dao.UserAccountDAO;
import optima.model.AuditLog;
import optima.model.Department;
import optima.model.Employee;
import optima.model.Permission;
import optima.model.Role;
import optima.model.UserAccount;
import optima.model.enums.AccountStatus;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.PasswordService;
import optima.service.ValidationResult;

/** GRASP Controller for UC-01 Manage User Access. */
public class UserAccessController extends UseCaseController {
    private final UserAccountDAO userDAO = new UserAccountDAO();
    private final RoleDAO roleDAO = new RoleDAO();
    private final DepartmentDAO deptDAO = new DepartmentDAO();
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final PasswordService pwd = new PasswordService();
    private final Map<String, Object> pending = new HashMap<>();
    private String lastTemporaryPassword;

    public UserAccessController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<UserAccount> openUserRoleManagement() {
        requirePermission(Modules.USER_ACCESS, Modules.VIEW);
        return userDAO.findAllWithDetails();
    }

    public FormData createUserAccount() {
        requirePermission(Modules.USER_ACCESS, Modules.CREATE);
        pending.clear();
        FormData form = new FormData();
        form.put("departments", deptDAO.findAllActive());
        form.put("roles", roleDAO.findAllActive());
        return form;
    }

    public ValidationResult enterUserDetails(String fullName, String employeeId, String username, String department,
                                             String role) {
        requirePermission(Modules.USER_ACCESS, Modules.CREATE);
        pending.clear();
        ValidationResult result = new ValidationResult();
        String user = username == null ? "" : username.trim().toLowerCase();
        if (blank(fullName) || blank(employeeId) || user.isEmpty() || blank(department) || blank(role)) {
            result.addError("form", "Full name, employee ID, username, department and role are all required.");
            flagInvalidFields(result);
            return result;
        }
        if (!user.matches("[a-z0-9._]{3,30}")) {
            result.addError("username", "Use 3-30 lower-case letters, digits, dots or underscores.");
        } else if (userDAO.existsByUsername(user)) {
            result.addError("username", "This username is already taken.");
        }
        Employee emp = employeeDAO.findById(employeeId.trim());
        UserAccount linked = emp == null ? null : userDAO.findByEmployeeId(emp.getEmployeeId());
        if (emp == null) {
            result.addError("employeeId", "No employee has this ID.");
        } else if (!emp.isActive()) {
            result.addError("employeeId", "This employee has exited the organisation.");
        } else if (linked != null) {
            result.addError("employeeId", "This employee already has the account '" + linked.getUsername() + "'.");
        } else if (!emp.getFullName().equalsIgnoreCase(fullName.trim())) {
            result.addError("fullName", "The name does not match employee " + emp.getEmployeeId() + " (" + emp.getFullName() + ").");
        }
        Role roleObj = roleDAO.findByName(role);
        if (roleObj == null || !roleObj.isActive()) {
            result.addError("role", "Unknown or inactive role.");
        }
        Department dept = deptDAO.findByName(department);
        if (dept == null || !dept.isActive()) {
            result.addError("department", "Unknown or inactive department.");
        }
        if (result.isValid()) {
            holdPendingDetails(emp, user, role);
            pending.put("roleObject", roleObj);
            pending.put("department", dept);
        } else {
            flagInvalidFields(result);
        }
        return result;
    }

    public List<Permission> confirmRolePermissions(String role) {
        Role r = roleDAO.findByName(role);
        return r == null ? List.of() : r.getPermissions();
    }

    public OperationResult confirmAccountCreation() {
        requirePermission(Modules.USER_ACCESS, Modules.CREATE);
        Employee emp = (Employee) pending.get("employee");
        if (emp == null) {
            return OperationResult.fail("Enter and validate the user details first.");
        }
        String username = (String) pending.get("username");
        if (userDAO.existsByUsername(username)) {
            return OperationResult.fail("The username '" + username + "' was taken in the meantime.");
        }
        UserAccount acc = createAccount(emp, username, (Role) pending.get("roleObject"), (Department) pending.get("department"));
        audit.record(currentUser, "CREATE_ACCOUNT", "UserAccount", username);
        pending.clear();
        Map<String, Object> data = new HashMap<>();
        data.put("username", username);
        data.put("temporaryPassword", lastTemporaryPassword);
        data.put("status", acc.getAccountStatus());
        return OperationResult.ok(username, data);
    }

    /** Messages 5.1.1 - 5.1.8 of the UC-01 sequence diagram. */
    private UserAccount createAccount(Employee emp, String username, Role role, Department department) {
        String tempPwd = pwd.generateTemporaryPassword();
        String salt = pwd.newSalt();
        String hash = pwd.hash(tempPwd, salt);
        UserAccount acc = emp.createAccount(username, role, department);
        acc.setPassword(hash, salt);
        acc.requirePasswordChange();
        acc.activate();
        userDAO.save(acc);
        lastTemporaryPassword = tempPwd;
        return acc;
    }

    /**
     * Reused by UC-04: provisions an Employee-role account for a new joiner.
     * The temporary password is available from getLastTemporaryPassword().
     */
    public UserAccount provisionEmployeeAccount(Employee emp) {
        Role role = roleDAO.findByName("Employee");
        if (role == null) {
            throw new IllegalStateException("The Employee role is not configured.");
        }
        String[] names = emp.getFullName().trim().toLowerCase().replaceAll("[^a-z ]", "").split("\\s+");
        String base = names.length > 1 ? names[0].charAt(0) + names[names.length - 1] : names[0];
        if (base.length() < 3) {
            base = (base + "user").substring(0, 4);
        }
        String username = base;
        for (int n = 2; userDAO.existsByUsername(username); n++) {
            username = base + n;
        }
        UserAccount acc = createAccount(emp, username, role, emp.getDepartment());
        audit.record(currentUser, "CREATE_ACCOUNT", "UserAccount", username);
        return acc;
    }

    public String getLastTemporaryPassword() {
        return lastTemporaryPassword;
    }

    private void holdPendingDetails(Employee emp, String username, String role) {
        pending.put("employee", emp);
        pending.put("username", username);
        pending.put("role", role);
    }

    // ---- account maintenance (deactivate / reactivate / reset) --------------------------------

    public OperationResult deactivateAccount(String username, String reason) {
        requirePermission(Modules.USER_ACCESS, Modules.UPDATE);
        UserAccount acc = userDAO.findById(username);
        if (acc == null) {
            return OperationResult.fail("Account not found.");
        }
        if (acc.getUsername().equals(currentUser.getUsername())) {
            return OperationResult.fail("You cannot deactivate your own account.");
        }
        if (blank(reason)) {
            return OperationResult.fail("A reason is required to deactivate an account.");
        }
        acc.deactivate(reason);
        userDAO.update(acc);
        audit.record(currentUser, "DEACTIVATE_ACCOUNT", "UserAccount", username, reason);
        return OperationResult.ok(username, null);
    }

    /** Reactivates an inactive or locked account and clears the failed-login counter. */
    public OperationResult activateAccount(String username) {
        requirePermission(Modules.USER_ACCESS, Modules.UPDATE);
        UserAccount acc = userDAO.findById(username);
        if (acc == null) {
            return OperationResult.fail("Account not found.");
        }
        acc.activate();
        userDAO.update(acc);
        audit.record(currentUser, "ACTIVATE_ACCOUNT", "UserAccount", username);
        return OperationResult.ok(username, null);
    }

    /** Issues a new temporary password that must be changed at the next login. */
    public OperationResult resetPassword(String username) {
        requirePermission(Modules.USER_ACCESS, Modules.UPDATE);
        UserAccount acc = userDAO.findById(username);
        if (acc == null) {
            return OperationResult.fail("Account not found.");
        }
        String tempPwd = pwd.generateTemporaryPassword();
        String salt = pwd.newSalt();
        acc.setPassword(pwd.hash(tempPwd, salt), salt);
        acc.requirePasswordChange();
        if (acc.getAccountStatus() == AccountStatus.LOCKED) {
            acc.activate();
        }
        acc.setFailedLoginCount(0);
        userDAO.update(acc);
        audit.record(currentUser, "RESET_PASSWORD", "UserAccount", username);
        return OperationResult.ok(username, Map.of("temporaryPassword", tempPwd));
    }

    public List<AuditLog> findAuditLog(String user, String action, LocalDate from, LocalDate to) {
        requirePermission(Modules.USER_ACCESS, Modules.VIEW);
        return new AuditLogDAO().findByFilter(user, action, from, to);
    }
}
