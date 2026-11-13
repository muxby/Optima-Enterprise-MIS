package optima.ui;

import java.io.File;
import java.util.List;

import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import optima.controller.RequestController;
import optima.model.Request;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.Priority;
import optima.model.enums.RequestStatus;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-07 Initiate Request (employee self-service portal). */
public class RequestPortalView extends BaseView {
    private RequestController controller;
    private final ComboBox<String> type = Ui.combo("Select type");
    private final ComboBox<String> category = Ui.combo("Select category");
    private final TextField subject = new TextField();
    private final TextArea description = new TextArea();
    private final TextField location = new TextField();
    private final ComboBox<Priority> priority = Ui.combo("Select priority");
    private final CheckBox confidential = new CheckBox("Confidential (only managers handling it can see the details)");
    private final Label attachmentLabel = Ui.note("No file attached");
    private File attachment;
    private final TableView<Request> requests = new Ui.Cols<Request>()
            .add("Ticket", Request::getTicketNumber)
            .add("Type", Request::getRequestType)
            .add("Category", Request::getCategory)
            .add("Subject", Request::getSubject)
            .add("Priority", Request::getPriority)
            .add("Status", Request::getStatus)
            .add("Submitted", Request::getSubmittedAt).build("You have not submitted any requests");
    private final TableView<StatusHistoryEntry> timeline = new Ui.Cols<StatusHistoryEntry>()
            .add("When", StatusHistoryEntry::getChangedAt)
            .add("Status", StatusHistoryEntry::getNewStatus)
            .add("By", h -> h.getChangedBy())
            .add("Remarks", StatusHistoryEntry::getRemarks).build("Select a request above");
    private final Label details = Ui.details("Select a request to see its progress.");
    private final ComboBox<Integer> rating = Ui.combo("Rating");
    private final TabPane tabs = new TabPane();
    private boolean validated;

    public RequestPortalView(UserAccount user) {
        super("My Requests", user);
    }

    @Override
    protected void bindController() {
        controller = new RequestController(currentUser);
    }

    @Override
    public void show() {
        description.setPrefRowCount(4);
        description.setWrapText(true);
        subject.setPromptText("Short summary, for example: Laptop does not start");
        location.setPromptText("Optional, for example: 2nd floor, desk 14");
        timeline.setPrefHeight(150);
        rating.getItems().setAll(1, 2, 3, 4, 5);
        GridPane form = Ui.form();
        Ui.row(form, "Type", type);
        Ui.row(form, "Category", category);
        Ui.row(form, "Subject", subject);
        Ui.row(form, "Description", description);
        Ui.row(form, "Location", location);
        Ui.row(form, "Priority", priority);
        Ui.row(form, "", confidential);
        Ui.row(form, "Attachment", Ui.bar(button("Choose file...", this::chooseFile), button("Remove", () -> {
            attachment = null;
            attachmentLabel.setText("No file attached");
        }), attachmentLabel));
        Tab create = new Tab("New request", Ui.section("Complaint or service request", form,
                Ui.bar(primary("Submit request", this::submit), button("Clear", this::openSelfServicePortalAndChooseNewRequest))));
        requests.getSelectionModel().selectedItemProperty().addListener((o, old, r) -> {
            if (r != null) {
                clearMessage();
                selectRequest(r.getTicketNumber());
            }
        });
        Tab mine = new Tab("My requests", new VBox(16,
                Ui.section("My requests", requests, Ui.bar(button("Refresh", this::openMyRequests))),
                Ui.section("Progress", details, timeline, Ui.bar(new Label("Rate the outcome"), rating,
                        button("Save rating", () -> viewResolvedOutcomeAndOptionallyRate(rating.getValue()))))));
        tabs.getTabs().setAll(create, mine);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setContent(tabs);
        openSelfServicePortalAndChooseNewRequest();
        openMyRequests();
    }

    private void chooseFile() {
        File file = new FileChooser().showOpenDialog(root.getScene().getWindow());
        if (file != null) {
            attachment = file;
            attachmentLabel.setText(file.getName());
        }
    }

    /** Test hook: attach a file without the file chooser. */
    public void setAttachment(File file) {
        attachment = file;
        attachmentLabel.setText(file == null ? "No file attached" : file.getName());
    }

    public void openSelfServicePortalAndChooseNewRequest() {
        attempt(() -> {
            FormData form = controller.openSelfServicePortalAndChooseNewRequest();
            List<String> types = form.list("types");
            List<String> categories = form.list("categories");
            List<Priority> priorities = form.list("priorities");
            type.getItems().setAll(types);
            category.getItems().setAll(categories);
            priority.getItems().setAll(priorities);
            priority.setValue(Priority.MEDIUM);
            type.setValue(null);
            category.setValue(null);
            subject.clear();
            description.clear();
            location.clear();
            confidential.setSelected(false);
            setAttachment(null);
            validated = false;
        });
    }

    private void submit() {
        enterRequest(type.getValue(), category.getValue(), subject.getText(), description.getText(), location.getText(),
                priority.getValue(), attachment);
        if (validated && confirm("Submit this request?", type.getValue() + " - " + subject.getText().trim()
                + "\nCategory: " + category.getValue() + " (handled by " + controller.getRoutedDepartment() + ")"
                + "\nPriority: " + Ui.fmt(priority.getValue()) + (attachment == null ? "" : "\nAttachment: " + attachment.getName()))) {
            submitRequest();
        }
    }

    public void enterRequest(String type, String category, String subject, String description, String location,
                             Priority priority, File attachment) {
        validated = false;
        attempt(() -> {
            controller.setConfidential(confidential.isSelected());
            ValidationResult result = controller.enterRequest(type, category, subject, description, location, priority,
                    attachment);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void submitRequest() {
        attempt(() -> {
            OperationResult result = controller.submitRequest();
            displayResult(result);
            if (result.isSuccess()) {
                Object hours = result.get("targetResponseHours");
                openSelfServicePortalAndChooseNewRequest();
                openMyRequests();
                ok("Request " + result.getReference() + " was submitted to " + result.get("department")
                        + (Integer.valueOf(0).equals(hours) ? "." : ". Target response time: " + hours + " hours."));
            }
        });
    }

    public void openMyRequests() {
        attempt(() -> requests.getItems().setAll(controller.openMyRequests()));
    }

    public void selectRequest(String ticketNumber) {
        attempt(() -> {
            timeline.getItems().setAll(controller.selectRequest(ticketNumber));
            Request r = controller.getCurrent();
            if (r == null) {
                details.setText("This request could not be found.");
                return;
            }
            details.setText(r.getTicketNumber() + "  |  " + r.getSubject() + "  |  " + Ui.fmt(r.getStatus())
                    + "\n" + r.getDescription() + "\nHandled by: " + r.getDepartment()
                    + (r.getResolutionRemarks() == null ? "" : "\nOutcome: " + r.getResolutionRemarks())
                    + (r.getResolutionDuration() == null ? "" : " (resolved in " + Ui.fmt(r.getResolutionDuration()) + ")")
                    + (r.getRating() == null ? "" : "\nYour rating: " + r.getRating() + " out of 5")
                    + (r.getAttachments().isEmpty() ? "" : "\nAttachment: " + r.getAttachments().get(0)));
            rating.setValue(null);
            rating.setDisable(r.getStatus() != RequestStatus.RESOLVED || r.getRating() != null);
        });
    }

    public void viewResolvedOutcomeAndOptionallyRate(Integer rating1to5) {
        if (rating1to5 == null) {
            showError("Choose a rating from 1 (poor) to 5 (excellent).");
            return;
        }
        attempt(() -> {
            OperationResult result = controller.viewResolvedOutcomeAndOptionallyRate(rating1to5);
            displayResult(result);
            if (result.isSuccess()) {
                selectRequest(result.getReference());
                ok("Thank you. Your rating of " + rating1to5 + " was saved.");
            }
        });
    }

    /** Test hook: switches to the given tab (0 = new request, 1 = my requests). */
    public void selectTab(int index) {
        tabs.getSelectionModel().select(index);
    }
}
