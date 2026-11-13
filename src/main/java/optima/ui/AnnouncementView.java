package optima.ui;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import optima.controller.AnnouncementController;
import optima.model.Announcement;
import optima.model.Department;
import optima.model.UserAccount;
import optima.model.enums.AudienceType;
import optima.model.enums.Priority;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-13 Publish Announcement. */
public class AnnouncementView extends BaseView {
    private AnnouncementController controller;
    private final TextField announcementTitle = new TextField();
    private final TextArea message = new TextArea();
    private final ComboBox<String> category = Ui.combo("Select category");
    private final ComboBox<AudienceType> audience = Ui.combo("Select audience");
    private final ListView<Department> departments = new ListView<>();
    private final ComboBox<Priority> priority = Ui.combo("Select priority");
    private final DatePicker publishDate = Ui.datePicker(LocalDate.now());
    private final ComboBox<LocalTime> publishTime = Ui.combo("Now");
    private final DatePicker expiryDate = Ui.datePicker(null);
    private final GridPane form = Ui.form();
    private final TableView<Announcement> published = new Ui.Cols<Announcement>()
            .add("Publish at", Announcement::getPublishAt)
            .add("Title", Announcement::getTitle)
            .add("Category", Announcement::getCategory)
            .add("Audience", Announcement::getAudienceType)
            .add("Priority", Announcement::getPriority)
            .add("Status", a -> Ui.fmt(a.getPublicationStatus()).charAt(0) + a.getPublicationStatus().substring(1).toLowerCase())
            .add("Expires", Announcement::getExpiresAt)
            .add("Author", a -> a.getAuthor()).build("No announcements yet");
    private boolean validated;

    public AnnouncementView(UserAccount user) {
        super("Announcements", user);
    }

    @Override
    protected void bindController() {
        controller = new AnnouncementController(currentUser);
    }

    @Override
    public void show() {
        message.setPrefRowCount(4);
        message.setWrapText(true);
        departments.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        departments.setPrefHeight(120);
        expiryDate.setPromptText("No expiry");
        audience.setOnAction(e -> layoutForm());
        publishTime.getItems().setAll(Ui.timeSlots());
        setContent(Ui.section("New announcement", form,
                        Ui.bar(primary("Publish", this::publish), button("Clear", this::openAnnouncementsAndChooseNewAnnouncement))),
                Ui.section("Announcements", published));
        openAnnouncementsAndChooseNewAnnouncement();
    }

    /** The department list is shown only for the "Selected departments" audience. */
    private void layoutForm() {
        form.getChildren().clear();
        Ui.row(form, "Title", announcementTitle);
        Ui.row(form, "Message", message);
        Ui.row(form, "Category", category);
        Ui.row(form, "Audience", audience);
        if (audience.getValue() == AudienceType.SELECTED_DEPARTMENTS) {
            Ui.row(form, "Departments (Ctrl+click)", departments);
        }
        Ui.row(form, "Priority", priority);
        Ui.row(form, "Publish on", Ui.bar(publishDate, publishTime));
        Ui.row(form, "Expires on", expiryDate);
    }

    public void openAnnouncementsAndChooseNewAnnouncement() {
        attempt(() -> {
            FormData data = controller.openAnnouncementsAndChooseNewAnnouncement();
            List<String> categories = data.list("categories");
            List<AudienceType> audiences = data.list("audiences");
            List<Department> depts = data.list("departments");
            List<Priority> priorities = data.list("priorities");
            category.getItems().setAll(categories);
            audience.getItems().setAll(audiences);
            departments.getItems().setAll(depts);
            priority.getItems().setAll(priorities);
            Announcement draft = controller.getCurrent(); // carries the executive defaults (ext. 1b)
            category.setValue("General");
            audience.setValue(draft.getAudienceType());
            priority.setValue(draft.getPriority() == null ? Priority.NORMAL : draft.getPriority());
            announcementTitle.clear();
            message.clear();
            publishDate.setValue(LocalDate.now());
            publishTime.setValue(null);
            expiryDate.setValue(null);
            layoutForm();
            published.getItems().setAll(controller.listAnnouncements());
            validated = false;
        });
    }

    /** Sends the form through the SSD operations 2-4, shows the preview with the recipient count, then publishes. */
    private void publish() {
        enterAnnouncement(announcementTitle.getText(), message.getText(), category.getValue());
        selectAudience(audience.getValue());
        LocalDateTime publishAt = publishDate.getValue() == null ? null
                : publishTime.getValue() == null && !publishDate.getValue().isAfter(LocalDate.now()) ? LocalDateTime.now()
                : LocalDateTime.of(publishDate.getValue(), publishTime.getValue() == null ? LocalTime.of(9, 0) : publishTime.getValue());
        setPriorityAndSchedule(priority.getValue(), publishAt, expiryDate.getValue());
        if (validated && confirm("Publish \"" + announcementTitle.getText().trim() + "\"?",
                "Reaches " + controller.getRecipientCount() + " employee(s) - " + Ui.fmt(audience.getValue()).toLowerCase()
                        + "\n" + (publishAt.isAfter(LocalDateTime.now().plusMinutes(1)) ? "Scheduled for " + Ui.fmt(publishAt)
                        : "Published now") + (expiryDate.getValue() == null ? "" : ", expires " + Ui.fmt(expiryDate.getValue()))
                        + (priority.getValue() == Priority.IMPORTANT ? "\nImportant: pinned at the top for every recipient." : ""))) {
            confirmPublication();
        }
    }

    public void enterAnnouncement(String title, String message, String category) {
        attempt(() -> controller.enterAnnouncement(title, message, category));
    }

    public void selectAudience(AudienceType audience) {
        attempt(() -> controller.selectAudience(audience, new ArrayList<>(departments.getSelectionModel().getSelectedItems())));
    }

    public void setPriorityAndSchedule(Priority priority, LocalDateTime publishDateTime, LocalDate expiryDate) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.setPriorityAndSchedule(priority, publishDateTime, expiryDate);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void confirmPublication() {
        attempt(() -> {
            OperationResult result = controller.confirmPublication();
            displayResult(result);
            if (result.isSuccess()) {
                openAnnouncementsAndChooseNewAnnouncement();
                ok("Announcement " + String.valueOf(result.get("status")).toLowerCase() + " for "
                        + result.get("recipients") + " employee(s)"
                        + (Boolean.TRUE.equals(result.get("pinned")) ? " and pinned as important." : "."));
            }
        });
    }

    /** Test hook: selects the given departments in the list. */
    public void selectDepartments(List<String> names) {
        departments.getSelectionModel().clearSelection();
        for (int i = 0; i < departments.getItems().size(); i++) {
            if (names.contains(departments.getItems().get(i).getDepartmentName())) {
                departments.getSelectionModel().select(i);
            }
        }
    }
}
