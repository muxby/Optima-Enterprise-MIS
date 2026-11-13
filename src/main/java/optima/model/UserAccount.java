package optima.model;

import java.time.LocalDateTime;

import optima.model.enums.AccountStatus;

/** GRASP Information Expert: answers permission questions through its Role. */
public class UserAccount {
    private String username;
    private String passwordHash;
    private String salt;
    private AccountStatus accountStatus = AccountStatus.PENDING;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime lastLoginAt;
    private int failedLoginCount;
    private boolean mustChangePassword;
    private String statusReason;

    private Role role;
    private Department department;
    private Employee employee;

    public UserAccount(String username, Role role, Department department) {
        this.username = username;
        this.role = role;
        this.department = department;
    }

    public void setPassword(String hash, String salt) {
        this.passwordHash = hash;
        this.salt = salt;
    }

    public void requirePasswordChange() {
        this.mustChangePassword = true;
    }

    public void activate() {
        this.accountStatus = AccountStatus.ACTIVE;
        this.failedLoginCount = 0;
        this.statusReason = null;
    }

    public void deactivate(String reason) {
        this.accountStatus = AccountStatus.INACTIVE;
        this.statusReason = reason;
    }

    /**
     * True when the role holds a permission on the module whose action or scope covers the
     * given scope (an action name such as "Create", or an audience such as ORGANISATION).
     */
    public boolean hasPermission(String module, Object scope) {
        if (role == null || accountStatus != AccountStatus.ACTIVE) {
            return false;
        }
        String wanted = scope == null ? "" : scope.toString();
        return role.getPermissions().stream().anyMatch(p -> p.getModuleName().equalsIgnoreCase(module)
                && (wanted.isEmpty() || "ALL".equalsIgnoreCase(p.getScope())
                || p.getScope().equalsIgnoreCase(wanted) || p.getActionName().equalsIgnoreCase(wanted)));
    }

    public boolean hasRole(String roleName) {
        return role != null && role.getRoleName().equalsIgnoreCase(roleName);
    }

    public String getRoleName() {
        return role == null ? "" : role.getRoleName();
    }

    public String getDisplayName() {
        return employee != null && employee.getFullName() != null ? employee.getFullName() : username;
    }

    @Override
    public String toString() {
        return username;
    }

    public String getUsername() { return username; } public void setUsername(String v) { this.username = v; }
    public String getPasswordHash() { return passwordHash; } public void setPasswordHash(String v) { this.passwordHash = v; }
    public String getSalt() { return salt; } public void setSalt(String v) { this.salt = v; }
    public AccountStatus getAccountStatus() { return accountStatus; } public void setAccountStatus(AccountStatus v) { this.accountStatus = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; } public void setLastLoginAt(LocalDateTime v) { this.lastLoginAt = v; }
    public int getFailedLoginCount() { return failedLoginCount; } public void setFailedLoginCount(int v) { this.failedLoginCount = v; }
    public boolean isMustChangePassword() { return mustChangePassword; } public void setMustChangePassword(boolean v) { this.mustChangePassword = v; }
    public String getStatusReason() { return statusReason; } public void setStatusReason(String v) { this.statusReason = v; }
    public Role getRole() { return role; } public void setRole(Role v) { this.role = v; }
    public Department getDepartment() { return department; } public void setDepartment(Department v) { this.department = v; }
    public Employee getEmployee() { return employee; } public void setEmployee(Employee v) { this.employee = v; }
}
