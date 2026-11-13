package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.Asset;
import optima.model.Branch;
import optima.model.Department;
import optima.model.Designation;
import optima.model.Employee;
import optima.model.EmploymentHistory;
import optima.model.enums.EmploymentStatus;
import optima.service.FormData;

public class EmployeeDAO extends JdbcRepository<Employee, String> {
    public EmployeeDAO() {
        super("employee", "employee_id");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, d.department_name, d.department_code, g.title as designation_title, "
                + "g.grade as designation_grade, b.branch_name, m.full_name as manager_name from employee t "
                + "join department d on d.department_id = t.department_id "
                + "left join designation g on g.designation_id = t.designation_id "
                + "left join branch b on b.branch_id = t.branch_id "
                + "left join employee m on m.employee_id = t.manager_id";
    }

    @Override
    protected Employee mapRow(ResultSet rs) throws SQLException {
        Employee e = new Employee(rs.getString("employee_id"), rs.getString("full_name"));
        e.setCnic(rs.getString("cnic"));
        e.setDateOfBirth(date(rs, "date_of_birth"));
        e.setContactNumber(rs.getString("contact_number"));
        e.setAddress(rs.getString("address"));
        e.setEmergencyContact(rs.getString("emergency_contact"));
        e.setJoiningDate(date(rs, "joining_date"));
        e.setEmploymentType(rs.getString("employment_type"));
        e.setEmploymentStatus(EmploymentStatus.valueOf(rs.getString("employment_status")));
        e.setBiometricId(rs.getString("biometric_id"));
        e.setExitClearance(rs.getString("exit_clearance"));
        e.setDepartment(DepartmentDAO.ref(rs, "department_id"));
        if (rs.getString("designation_id") != null) {
            Designation g = new Designation(rs.getString("designation_id"), rs.getString("designation_title"));
            g.setGrade(rs.getString("designation_grade"));
            e.setDesignation(g);
        }
        if (rs.getString("branch_id") != null) {
            e.setBranch(new Branch(rs.getString("branch_id"), rs.getString("branch_name")));
        }
        if (rs.getString("manager_id") != null) {
            e.setManager(new Employee(rs.getString("manager_id"), rs.getString("manager_name")));
        }
        return e;
    }

    @Override
    public List<Employee> findAll() {
        return query(baseSelect() + " order by t.full_name", this::mapRow);
    }

    /** Departments, designations, reporting managers, branches and employment types for the onboarding form. */
    public FormData loadOnboardingOptions() {
        FormData form = new FormData();
        form.put("departments", new DepartmentDAO().findAllActive());
        form.put("designations", query("select * from designation where status = 'Active' order by title", rs -> {
            Designation g = new Designation(rs.getString("designation_id"), rs.getString("title"));
            g.setGrade(rs.getString("grade"));
            g.setDepartmentId(rs.getString("department_id"));
            return g;
        }));
        form.put("managers", query(baseSelect() + " where t.employment_status <> 'EXITED' order by t.full_name", this::mapRow));
        form.put("branches", query("select * from branch where status = 'Active' order by branch_name", rs -> {
            Branch b = new Branch(rs.getString("branch_id"), rs.getString("branch_name"));
            b.setCity(rs.getString("city"));
            return b;
        }));
        form.put("employmentTypes", List.of("Permanent", "Contract", "Part-time", "Intern"));
        form.put("statuses", List.of(EmploymentStatus.PROBATION, EmploymentStatus.CONFIRMED));
        return form;
    }

    public boolean existsByCnic(String cnic) {
        return exists("select 1 from employee where cnic = ?", cnic);
    }

    public boolean existsByBiometricId(String biometricId) {
        return exists("select 1 from employee where biometric_id = ?", biometricId);
    }

    /** Exact employee ID first, otherwise the first name match; held assets are loaded. */
    public Employee findByIdOrName(String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        String q = query.trim();
        Employee e = queryOne(baseSelect() + " where lower(t.employee_id) = lower(?) or lower(t.full_name) like lower(?) "
                + "order by (lower(t.employee_id) = lower(?)) desc, t.full_name limit 1", this::mapRow, q, "%" + q + "%", q);
        if (e != null) {
            loadHeldAssets(e);
        }
        return e;
    }

    private void loadHeldAssets(Employee e) {
        e.getHeldAssets().clear();
        e.getHeldAssets().addAll(query("select al.*, a.category, a.make, a.model, a.serial_number, a.asset_status, "
                + "a.condition, a.location, a.purchase_date, a.purchase_cost, a.warranty_expiry "
                + "from asset_allocation al join asset a on a.asset_tag = al.asset_tag "
                + "where al.employee_id = ? and al.return_date is null order by al.allocation_date", rs -> {
                    Asset asset = AssetDAO.mapAsset(rs);
                    return AssetDAO.mapAllocation(rs, asset, e);
                }, e.getEmployeeId()));
    }

    /** Employee and first history entry are stored together (one transaction). */
    public void saveWithHistory(Employee e, EmploymentHistory h) {
        inTransaction(() -> {
            execute("insert into employee (employee_id, full_name, cnic, date_of_birth, contact_number, address, "
                    + "emergency_contact, joining_date, employment_type, employment_status, biometric_id, exit_clearance, "
                    + "department_id, designation_id, manager_id, branch_id) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    e.getEmployeeId(), e.getFullName(), e.getCnic(), e.getDateOfBirth(), e.getContactNumber(),
                    e.getAddress(), e.getEmergencyContact(), e.getJoiningDate(), e.getEmploymentType(),
                    e.getEmploymentStatus(), e.getBiometricId(), e.getExitClearance(),
                    e.getDepartment().getDepartmentId(),
                    e.getDesignation() == null ? null : e.getDesignation().getDesignationId(),
                    e.getManager() == null ? null : e.getManager().getEmployeeId(),
                    e.getBranch() == null ? null : e.getBranch().getBranchId());
            h.setHistoryId(insertReturningId("insert into employment_history (employee_id, effective_date, change_type, "
                    + "remarks, recorded_at, old_department_id, new_department_id, old_designation_id, new_designation_id) "
                    + "values (?, ?, ?, ?, ?, ?, ?, ?, ?) returning history_id",
                    e.getEmployeeId(), h.getEffectiveDate(), h.getChangeType(), h.getRemarks(), h.getRecordedAt(),
                    id(h.getOldDepartment()), id(h.getNewDepartment()),
                    h.getOldDesignation() == null ? null : h.getOldDesignation().getDesignationId(),
                    h.getNewDesignation() == null ? null : h.getNewDesignation().getDesignationId()));
        });
    }

    private static String id(Department d) {
        return d == null ? null : d.getDepartmentId();
    }
}
