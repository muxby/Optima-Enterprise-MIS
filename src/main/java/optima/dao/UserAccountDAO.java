package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.Employee;
import optima.model.Role;
import optima.model.UserAccount;
import optima.model.enums.AccountStatus;

public class UserAccountDAO extends JdbcRepository<UserAccount, String> {
    public UserAccountDAO() {
        super("user_account", "username");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, r.role_name, r.description as role_description, d.department_name, d.department_code, "
                + "e.full_name as employee_name from user_account t "
                + "join role r on r.role_id = t.role_id "
                + "left join department d on d.department_id = t.department_id "
                + "left join employee e on e.employee_id = t.employee_id";
    }

    @Override
    protected UserAccount mapRow(ResultSet rs) throws SQLException {
        Role role = new Role(rs.getString("role_id"), rs.getString("role_name"));
        role.setDescription(rs.getString("role_description"));
        UserAccount a = new UserAccount(rs.getString("username"), role, DepartmentDAO.ref(rs, "department_id"));
        a.setPassword(rs.getString("password_hash"), rs.getString("salt"));
        a.setAccountStatus(AccountStatus.valueOf(rs.getString("account_status")));
        a.setCreatedAt(dateTime(rs, "created_at"));
        a.setLastLoginAt(dateTime(rs, "last_login_at"));
        a.setFailedLoginCount(rs.getInt("failed_login_count"));
        a.setMustChangePassword(rs.getBoolean("must_change_password"));
        if (rs.getString("employee_id") != null) {
            a.setEmployee(new Employee(rs.getString("employee_id"), rs.getString("employee_name")));
        }
        return a;
    }

    public List<UserAccount> findAllWithDetails() {
        return query(baseSelect() + " order by t.username", this::mapRow);
    }

    public boolean existsByUsername(String username) {
        return exists("select 1 from user_account where lower(username) = lower(?)", username);
    }

    public UserAccount findByEmployeeId(String employeeId) {
        return queryOne(baseSelect() + " where t.employee_id = ?", this::mapRow, employeeId);
    }

    public long count() {
        Long n = queryOne("select count(*) from user_account", rs -> rs.getLong(1));
        return n == null ? 0 : n;
    }

    @Override
    public void save(UserAccount a) {
        execute("insert into user_account (username, password_hash, salt, account_status, created_at, last_login_at, "
                + "failed_login_count, must_change_password, role_id, department_id, employee_id) "
                + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                a.getUsername(), a.getPasswordHash(), a.getSalt(), a.getAccountStatus(), a.getCreatedAt(),
                a.getLastLoginAt(), a.getFailedLoginCount(), a.isMustChangePassword(), a.getRole().getRoleId(),
                a.getDepartment() == null ? null : a.getDepartment().getDepartmentId(),
                a.getEmployee() == null ? null : a.getEmployee().getEmployeeId());
    }

    @Override
    public void update(UserAccount a) {
        execute("update user_account set password_hash = ?, salt = ?, account_status = ?, last_login_at = ?, "
                + "failed_login_count = ?, must_change_password = ?, role_id = ?, department_id = ? where username = ?",
                a.getPasswordHash(), a.getSalt(), a.getAccountStatus(), a.getLastLoginAt(), a.getFailedLoginCount(),
                a.isMustChangePassword(), a.getRole().getRoleId(),
                a.getDepartment() == null ? null : a.getDepartment().getDepartmentId(), a.getUsername());
    }
}
