package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.Department;

public class DepartmentDAO extends JdbcRepository<Department, String> {
    public DepartmentDAO() {
        super("department", "department_id");
    }

    @Override
    protected Department mapRow(ResultSet rs) throws SQLException {
        Department d = new Department(rs.getString("department_id"), rs.getString("department_name"),
                rs.getString("department_code"));
        d.setStatus(rs.getString("status"));
        d.setCreatedAt(dateTime(rs, "created_at"));
        return d;
    }

    /** Builds a department reference from joined columns, or null when the row has no department. */
    static Department ref(ResultSet rs, String idColumn) throws SQLException {
        String id = rs.getString(idColumn);
        return id == null ? null : new Department(id, rs.getString("department_name"), rs.getString("department_code"));
    }

    public List<Department> findAllActive() {
        return query(baseSelect() + " where t.status = 'Active' order by t.department_name", this::mapRow);
    }

    public Department findByName(String name) {
        return queryOne(baseSelect() + " where lower(t.department_name) = lower(?)", this::mapRow, name);
    }
}
