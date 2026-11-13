package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import optima.model.Permission;
import optima.model.Role;

public class RoleDAO extends JdbcRepository<Role, String> {
    public RoleDAO() {
        super("role", "role_id");
    }

    @Override
    protected Role mapRow(ResultSet rs) throws SQLException {
        Role r = new Role(rs.getString("role_id"), rs.getString("role_name"));
        r.setDescription(rs.getString("description"));
        r.setActive(rs.getBoolean("is_active"));
        r.setCreatedAt(dateTime(rs, "created_at"));
        return r;
    }

    @Override
    public Role findById(String id) {
        return withPermissions(super.findById(id));
    }

    public List<Role> findAllActive() {
        return query(baseSelect() + " where t.is_active order by t.role_name", this::mapRow);
    }

    public Role findByName(String name) {
        return withPermissions(queryOne(baseSelect() + " where lower(t.role_name) = lower(?)", this::mapRow, name));
    }

    private Role withPermissions(Role role) {
        if (role != null) {
            role.setPermissions(query("select p.* from permission p join role_permission rp "
                    + "on rp.permission_id = p.permission_id where rp.role_id = ? order by p.module_name, p.action_name",
                    rs -> new Permission(rs.getString("permission_id"), rs.getString("module_name"),
                            rs.getString("action_name"), rs.getString("scope"), rs.getString("description")),
                    role.getRoleId()));
        }
        return role;
    }
}
