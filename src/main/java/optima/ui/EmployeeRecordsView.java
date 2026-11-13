package optima.ui;

import java.time.LocalDate;
import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import optima.controller.EmployeeRecordsController;
import optima.model.Department;
import optima.model.Designation;
import optima.model.Employee;
import optima.model.UserAccount;
import optima.model.enums.EmploymentStatus;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-04 Manage Employee Records. */
public class EmployeeRecordsView extends BaseView {
    private EmployeeRecordsController controller;
    private final TableView<Employee> directory = new Ui.Cols<Employee>()
            .add("Employee ID", Employee::getEmployeeId)
            .add("Name", Employee::getFullName)
            .add("Department", e -> e.getDepartment())
            .add("Designation", e -> e.getDesignation() == null ? "" : e.getDesignation().getTitle())
            .add("Manager", e -> e.getManager() == null ? "" : e.getManager().getFullName())
            .add("Joined", Employee::getJoiningDate)
            .add("Status", Employee::getEmploymentStatus).build();
    private final TextField fullName = new TextField();
    private final TextField cnic = new TextField();
    private final DatePicker dateOfBirth = Ui.datePicker(null);
    private final TextField contact = new TextField();
    private final TextField address = new TextField();
    private final TextField emergencyContact = new TextField();
    private final ComboBox<Department> department = Ui.combo("Select department");
    private final ComboBox<Designation> designation = Ui.combo("Select designation");
    private final ComboBox<Employee> manager = Ui.combo("None");
    private final DatePicker joiningDate = Ui.datePicker(LocalDate.now());
    private final ComboBox<String> employmentType = Ui.combo("Select type");
    private final ComboBox<EmploymentStatus> initialStatus = Ui.combo("Select status");
    private final TextField biometricId = new TextField();
    private List<Designation> allDesignations = List.of();
    private boolean validated;

    public EmployeeRecordsView(UserAccount user) {
        super("Employee Records", user);
    }

    @Override
    protected void bindController() {
        controller = new EmployeeRecordsController(currentUser);
    }

    @Override
    public void show() {
        cnic.setPromptText("12345-1234567-1");
        contact.setPromptText("For example 0300-1234567");
        biometricId.setPromptText("Enrolment ID on the attendance device");
        directory.setPrefHeight(500);
        GridPane personal = Ui.form();
        Ui.row(personal, "Full name", fullName);
        Ui.row(personal, "CNIC", cnic);
        Ui.row(personal, "Date of birth", dateOfBirth);
        Ui.row(personal, "Contact number", contact);
        Ui.row(personal, "Address", address);
        Ui.row(personal, "Emergency contact", emergencyContact);
        GridPane employment = Ui.form();
        Ui.row(employment, "Department", department);
        Ui.row(employment, "Designation", designation);
        Ui.row(employment, "Reporting manager", manager);
        Ui.row(employment, "Joining date", joiningDate);
        Ui.row(employment, "Employment type", employmentType);
        Ui.row(employment, "Initial status", initialStatus);
        Ui.row(employment, "Biometric ID", biometricId);
        department.setOnAction(e -> {
            Department d = department.getValue();
            designation.getItems().setAll(allDesignations.stream().filter(g -> d == null || g.getDepartmentId() == null
                    || g.getDepartmentId().equals(d.getDepartmentId())).toList());
        });
        VBox left = Ui.section("Personal details", personal);
        VBox right = Ui.section("Employment details", employment);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        Tab onboard = new Tab("Onboard employee", new VBox(16, new HBox(16, left, right),
                Ui.bar(primary("Onboard employee", this::onboard), button("Clear", this::openEmployeeRecordsAndChooseOnboard))));
        Tab list = new Tab("Employee directory", Ui.section("Employees", directory, Ui.bar(button("Refresh", this::refresh))));
        TabPane tabs = new TabPane(onboard, list);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setContent(tabs);
        openEmployeeRecordsAndChooseOnboard();
        refresh();
    }

    private void refresh() {
        attempt(() -> directory.getItems().setAll(controller.listEmployees()));
    }

    public void openEmployeeRecordsAndChooseOnboard() {
        attempt(() -> {
            FormData form = controller.openEmployeeRecordsAndChooseOnboard();
            List<Department> departments = form.list("departments");
            List<Employee> managers = form.list("managers");
            List<String> types = form.list("employmentTypes");
            List<EmploymentStatus> statuses = form.list("statuses");
            allDesignations = form.list("designations");
            department.getItems().setAll(departments);
            designation.getItems().setAll(allDesignations);
            manager.getItems().setAll(managers);
            employmentType.getItems().setAll(types);
            initialStatus.getItems().setAll(statuses);
            initialStatus.setValue(EmploymentStatus.PROBATION);
            for (TextField f : List.of(fullName, cnic, contact, address, emergencyContact, biometricId)) {
                f.clear();
            }
            dateOfBirth.setValue(null);
            department.setValue(null);
            designation.setValue(null);
            manager.setValue(null);
            employmentType.setValue(null);
            joiningDate.setValue(LocalDate.now());
            validated = false;
        });
    }

    /** Sends both parts of the form, shows the review summary with the generated ID, then saves. */
    private void onboard() {
        enterPersonalDetails(fullName.getText(), cnic.getText(), dateOfBirth.getValue(), contact.getText(),
                address.getText(), emergencyContact.getText());
        enterEmploymentDetails(department.getValue() == null ? null : department.getValue().getDepartmentName(),
                designation.getValue() == null ? null : designation.getValue().getDesignationId(),
                manager.getValue() == null ? null : manager.getValue().getEmployeeId(), joiningDate.getValue(),
                employmentType.getValue(), initialStatus.getValue(), biometricId.getText());
        if (validated && confirm("Onboard " + fullName.getText().trim() + "?",
                "Employee ID: " + controller.getGeneratedEmployeeId() + "\nCNIC: " + cnic.getText().trim()
                        + "\n" + department.getValue() + " - " + designation.getValue().getTitle() + "\nJoins "
                        + Ui.fmt(joiningDate.getValue()) + " as " + employmentType.getValue() + " ("
                        + Ui.fmt(initialStatus.getValue()) + ")\nBiometric ID: " + biometricId.getText().trim()
                        + "\n\nA user account with the Employee role is created automatically.")) {
            confirmEmployeeRecord();
        }
    }

    public void enterPersonalDetails(String fullName, String cnic, LocalDate dateOfBirth, String contact, String address,
                                     String emergencyContact) {
        attempt(() -> controller.enterPersonalDetails(fullName, cnic, dateOfBirth, contact, address, emergencyContact));
    }

    public void enterEmploymentDetails(String department, String designation, String manager, LocalDate joiningDate,
                                       String employmentType, EmploymentStatus initialStatus, String biometricId) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterEmploymentDetails(department, designation, manager, joiningDate,
                    employmentType, initialStatus, biometricId);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmEmployeeRecord() {
        attempt(() -> {
            OperationResult result = controller.confirmEmployeeRecord();
            displayResult(result);
            if (result.isSuccess()) {
                String account = result.get("username") == null
                        ? "The account could not be created automatically. The System Administrator was notified."
                        : "Username: " + result.get("username") + "\nTemporary password: " + result.get("temporaryPassword");
                info("Employee onboarded", "Employee ID: " + result.get("employeeId") + "\n" + account
                        + "\n\nBiometric ID linked: " + Ui.fmt(result.get("biometricLinked"))
                        + "\nThe IT Manager was notified about the new joiner.");
                openEmployeeRecordsAndChooseOnboard();
                refresh();
                ok("Employee " + result.getReference() + " was onboarded.");
            }
        });
    }
}
