package optima.ui;

import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import optima.controller.UserAccessController;
import optima.model.AuditLog;
import optima.model.Department;
import optima.model.Permission;
import optima.model.Role;
import optima.model.UserAccount;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-01 Manage User Access. */
public class UserAccessView extends BaseView {
    private UserAccessController controller;
    private final TableView<UserAccount> accounts = new Ui.Cols<UserAccount>()
            .add("Username", UserAccount::getUsername)
            .add("Name", UserAccount::getDisplayName)
            .add("Role", UserAccount::getRoleName)
            .add("Department", a -> a.getDepartment())
            .add("Status", UserAccount::getAccountStatus)
            .add("Last login", UserAccount::getLastLoginAt).build();
    private final TableView<Permission> permissions = new Ui.Cols<Permission>()
            .add("Module", p -> p.getModuleName().replace('_', ' '))
            .add("Action", Permission::getActionName)
            .add("Scope", Permission::getScope).build("Select a role to see what it may do");
    private final TableView<AuditLog> auditLog = new Ui.Cols<AuditLog>()
            .add("Time", AuditLog::getTimestamp)
            .add("User", a -> a.getActor())
            .add("Action", a -> a.getAction().replace('_', ' '))
            .add("Record", a -> a.getEntityType() + " " + a.getEntityId())
            .add("Details", AuditLog::getDetails).build("Choose Search to load the audit log");
    private final TextField fullName = new TextField();
    private final TextField employeeId = new TextField();
    private final TextField username = new TextField();
    private final ComboBox<Department> department = Ui.combo("Select department");
    private final ComboBox<Role> role = Ui.combo("Select role");
    private boolean validated;

    public UserAccessView(UserAccount user) {
        super("User Access", user);
    }

    @Override
    protected void bindController() {
        controller = new UserAccessController(currentUser);
    }

    @Override
    public void show() {
        GridPane form = Ui.form();
        Ui.row(form, "Employee ID", employeeId);
        Ui.row(form, "Full name", fullName);
        Ui.row(form, "Username", username);
        Ui.row(form, "Department", department);
        Ui.row(form, "Role", role);
        employeeId.setPromptText("Unlinked demo IDs: EMP-2024-0009 (Sara Khan), EMP-2024-0010 (Hamza Tariq)");
        fullName.setPromptText("Exactly as on the employee record");
        username.setPromptText("3-30 lower-case letters, digits, dots");
        permissions.setPrefHeight(150);
        role.setOnAction(e -> {
            if (role.getValue() != null) {
                confirmRolePermissions(role.getValue().getRoleName());
            }
        });
        Tab accountsTab = new Tab("Accounts", new VBox(16,
                Ui.section("User accounts", accounts, Ui.bar(
                        button("Deactivate", this::deactivate),
                        button("Reactivate / unlock", this::activate),
                        button("Reset password", this::resetPassword),
                        button("Refresh", this::openUserRoleManagement))),
                Ui.section("New account", form, Ui.note("Permissions of the selected role"), permissions,
                        Ui.bar(primary("Create account", this::create), button("Clear", this::createUserAccount)))));
        Tab auditTab = new Tab("Audit log", auditPane());
        TabPane tabs = new TabPane(accountsTab, auditTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setContent(tabs);
        openUserRoleManagement();
        createUserAccount();
    }

    public void openUserRoleManagement() {
        attempt(() -> accounts.getItems().setAll(controller.openUserRoleManagement()));
    }

    public void createUserAccount() {
        attempt(() -> {
            FormData data = controller.createUserAccount();
            List<Department> departments = data.list("departments");
            List<Role> roles = data.list("roles");
            department.getItems().setAll(departments);
            role.getItems().setAll(roles);
            fullName.clear();
            employeeId.clear();
            username.clear();
            department.setValue(null);
            role.setValue(null);
            permissions.getItems().clear();
            validated = false;
        });
    }

    /** Validates the form, asks for confirmation with the role's permissions, then creates the account. */
    private void create() {
        String roleName = role.getValue() == null ? null : role.getValue().getRoleName();
        enterUserDetails(fullName.getText(), employeeId.getText(), username.getText(),
                department.getValue() == null ? null : department.getValue().getDepartmentName(), roleName);
        if (!validated) {
            return;
        }
        confirmRolePermissions(roleName);
        if (confirm("Create this account?", "Username: " + username.getText().trim().toLowerCase() + "\nEmployee: "
                + fullName.getText().trim() + " (" + employeeId.getText().trim() + ")\nRole: " + roleName + " - "
                + permissions.getItems().size() + " permission(s)\n\nA temporary password will be generated.")) {
            confirmAccountCreation();
        }
    }

    public void enterUserDetails(String fullName, String employeeId, String username, String department, String role) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterUserDetails(fullName, employeeId, username, department, role);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmRolePermissions(String role) {
        attempt(() -> permissions.getItems().setAll(controller.confirmRolePermissions(role)));
    }

    public void confirmAccountCreation() {
        attempt(() -> {
            OperationResult result = controller.confirmAccountCreation();
            displayResult(result);
            if (result.isSuccess()) {
                info("Account created", "Username: " + result.get("username") + "\nTemporary password: "
                        + result.get("temporaryPassword") + "\n\nGive these to the user. The password must be changed "
                        + "at the first sign-in.");
                openUserRoleManagement();
                createUserAccount();
                ok("Account " + result.getReference() + " created and recorded in the audit log.");
            }
        });
    }

    private UserAccount selected() {
        UserAccount a = accounts.getSelectionModel().getSelectedItem();
        if (a == null) {
            showError("Select an account in the table first.");
        }
        return a;
    }

    private void deactivate() {
        UserAccount a = selected();
        if (a == null) {
            return;
        }
        String reason = Dialogs.get().prompt(title, "Reason for deactivating " + a.getUsername());
        if (reason != null) {
            OperationResult result = controller.deactivateAccount(a.getUsername(), reason);
            openUserRoleManagement();
            displayResult(result);
            if (result.isSuccess()) {
                ok(a.getUsername() + " was deactivated and can no longer sign in.");
            }
        }
    }

    private void activate() {
        UserAccount a = selected();
        if (a != null) {
            OperationResult result = controller.activateAccount(a.getUsername());
            openUserRoleManagement();
            displayResult(result);
            if (result.isSuccess()) {
                ok(a.getUsername() + " is active again.");
            }
        }
    }

    private void resetPassword() {
        UserAccount a = selected();
        if (a != null && confirm("Reset the password of " + a.getUsername() + "?",
                "A new temporary password is generated and the old one stops working.")) {
            OperationResult result = controller.resetPassword(a.getUsername());
            displayResult(result);
            if (result.isSuccess()) {
                info("Password reset", "Temporary password for " + a.getUsername() + ": " + result.get("temporaryPassword"));
                openUserRoleManagement();
                ok("Password of " + a.getUsername() + " was reset.");
            }
        }
    }

    private javafx.scene.Node auditPane() {
        auditLog.setPrefHeight(460);
        TextField user = new TextField();
        user.setPromptText("User");
        TextField action = new TextField();
        action.setPromptText("Action");
        DatePicker from = Ui.datePicker(null);
        from.setPromptText("From date");
        DatePicker to = Ui.datePicker(null);
        to.setPromptText("To date");
        return Ui.section("Audit log", Ui.bar(user, action, from, to, primary("Search", () -> auditLog.getItems().setAll(
                controller.findAuditLog(user.getText(), action.getText(), from.getValue(), to.getValue())))), auditLog);
    }
}
