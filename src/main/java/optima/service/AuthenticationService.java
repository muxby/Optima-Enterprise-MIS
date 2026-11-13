package optima.service;

import java.time.LocalDateTime;
import java.util.Map;

import optima.dao.DepartmentDAO;
import optima.dao.EmployeeDAO;
import optima.dao.RoleDAO;
import optima.dao.UserAccountDAO;
import optima.model.Employee;
import optima.model.Role;
import optima.model.UserAccount;
import optima.model.enums.AccountStatus;

/**
 * Pure Fabrication for sign-in. The deliverables assume an authenticated actor in every use case;
 * this service provides that precondition (login, lock-out, forced password change).
 */
public class AuthenticationService {
    public static final int MAX_FAILED_LOGINS = 5;
    public static final String DEMO_PASSWORD = "Optima@123";

    private final UserAccountDAO userDAO = new UserAccountDAO();
    private final RoleDAO roleDAO = new RoleDAO();
    private final EmployeeDAO employeeDAO = new EmployeeDAO();
    private final PasswordService pwd = new PasswordService();

    public OperationResult login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            return OperationResult.fail("Enter your username and password.");
        }
        UserAccount acc = userDAO.findById(username.trim().toLowerCase());
        if (acc == null) {
            return OperationResult.fail("Invalid username or password.");
        }
        if (acc.getAccountStatus() == AccountStatus.LOCKED) {
            return OperationResult.fail("This account is locked. Ask the System Administrator to reset it.");
        }
        if (acc.getAccountStatus() != AccountStatus.ACTIVE) {
            return OperationResult.fail("This account is not active.");
        }
        if (!pwd.matches(password, acc.getPasswordHash(), acc.getSalt())) {
            acc.setFailedLoginCount(acc.getFailedLoginCount() + 1);
            if (acc.getFailedLoginCount() >= MAX_FAILED_LOGINS) {
                acc.setAccountStatus(AccountStatus.LOCKED);
            }
            userDAO.update(acc);
            return OperationResult.fail(acc.getAccountStatus() == AccountStatus.LOCKED
                    ? "Too many failed attempts - the account is now locked."
                    : "Invalid username or password.");
        }
        acc.setFailedLoginCount(0);
        acc.setLastLoginAt(LocalDateTime.now());
        userDAO.update(acc);
        acc.setRole(roleDAO.findById(acc.getRole().getRoleId()));
        if (acc.getEmployee() != null) {
            Employee emp = employeeDAO.findById(acc.getEmployee().getEmployeeId());
            if (emp != null) {
                emp.setAccount(acc);
                acc.setEmployee(emp);
            }
        }
        AuditLogger.getInstance().record(acc, "LOGIN", "UserAccount", acc.getUsername());
        return OperationResult.ok(acc.getUsername(), Map.of("account", acc));
    }

    public OperationResult changePassword(UserAccount acc, String currentPassword, String newPassword) {
        if (!pwd.matches(currentPassword, acc.getPasswordHash(), acc.getSalt())) {
            return OperationResult.fail("The current password is not correct.");
        }
        if (!pwd.meetsPolicy(newPassword)) {
            return OperationResult.fail("The new password needs at least " + pwd.getMinLength()
                    + " characters with a letter and a digit.");
        }
        if (newPassword.equals(currentPassword)) {
            return OperationResult.fail("The new password must differ from the current one.");
        }
        String salt = pwd.newSalt();
        acc.setPassword(pwd.hash(newPassword, salt), salt);
        acc.setMustChangePassword(false);
        userDAO.update(acc);
        AuditLogger.getInstance().record(acc, "CHANGE_PASSWORD", "UserAccount", acc.getUsername());
        return OperationResult.ok(acc.getUsername(), null);
    }

    /**
     * First start on a fresh database: creates one demo account per role for the seeded employees,
     * all with the password {@link #DEMO_PASSWORD}. Returns true when accounts were created.
     */
    public boolean ensureDemoAccounts() {
        if (userDAO.count() > 0) {
            return false;
        }
        String[][] demo = {
            {"admin", "EMP-2020-0002", "System Administrator"},
            {"hr", "EMP-2020-0003", "HR Manager"},
            {"itmanager", "EMP-2021-0004", "IT Manager"},
            {"adminmgr", "EMP-2021-0005", "Admin Manager"},
            {"finance", "EMP-2021-0006", "Finance Manager"},
            {"executive", "EMP-2020-0001", "Executive Management"},
            {"zainab", "EMP-2023-0007", "Employee"},
            {"omar", "EMP-2023-0008", "Employee"},
        };
        DepartmentDAO deptDAO = new DepartmentDAO();
        for (String[] d : demo) {
            Employee emp = employeeDAO.findById(d[1]);
            Role role = roleDAO.findByName(d[2]);
            if (emp == null || role == null) {
                continue;
            }
            UserAccount acc = emp.createAccount(d[0], role, deptDAO.findById(emp.getDepartment().getDepartmentId()));
            String salt = pwd.newSalt();
            acc.setPassword(pwd.hash(DEMO_PASSWORD, salt), salt);
            acc.activate();
            userDAO.save(acc);
        }
        return true;
    }
}
