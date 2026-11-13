package optima.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** GRASP Information Expert: a role knows the permissions it grants. */
public class Role {
    private String roleId;
    private String roleName;
    private String description;
    private boolean isActive = true;
    private LocalDateTime createdAt;
    private List<Permission> permissions = new ArrayList<>();

    public Role(String roleId, String roleName) {
        this.roleId = roleId;
        this.roleName = roleName;
    }

    public List<Permission> getPermissions() {
        return permissions;
    }

    public boolean grants(String module, String action) {
        return permissions.stream().anyMatch(p -> p.getModuleName().equalsIgnoreCase(module)
                && p.getActionName().equalsIgnoreCase(action));
    }

    public void setPermissions(List<Permission> p) {
        this.permissions = p == null ? new ArrayList<>() : p;
    }

    @Override
    public String toString() {
        return roleName;
    }

    public String getRoleId() { return roleId; } public void setRoleId(String v) { this.roleId = v; }
    public String getRoleName() { return roleName; } public void setRoleName(String v) { this.roleName = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
    public boolean isActive() { return isActive; } public void setActive(boolean v) { this.isActive = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
}
