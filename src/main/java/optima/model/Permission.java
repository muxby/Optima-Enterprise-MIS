package optima.model;

public class Permission {
    private String permissionId;
    private String moduleName;
    private String actionName;
    private String scope;
    private String description;

    public Permission(String permissionId, String moduleName, String actionName, String scope, String description) {
        this.permissionId = permissionId;
        this.moduleName = moduleName;
        this.actionName = actionName;
        this.scope = scope;
        this.description = description;
    }

    public String getPermissionId() { return permissionId; } public void setPermissionId(String v) { this.permissionId = v; }
    public String getModuleName() { return moduleName; } public void setModuleName(String v) { this.moduleName = v; }
    public String getActionName() { return actionName; } public void setActionName(String v) { this.actionName = v; }
    public String getScope() { return scope; } public void setScope(String v) { this.scope = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
}
