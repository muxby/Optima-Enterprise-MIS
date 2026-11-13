package optima.ui;

import java.util.function.Supplier;

import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;

import optima.controller.RequestHandlingController;
import optima.model.Request;
import optima.model.RequestAttachment;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.RequestStatus;
import optima.service.OperationResult;

/** Boundary of UC-08 Handle Request (Admin Manager / IT Manager). */
public class RequestQueueView extends BaseView {
    private RequestHandlingController controller;
    private final TableView<Request> queue = new Ui.Cols<Request>()
            .add("Ticket", Request::getTicketNumber)
            .add("Priority", Request::getPriority)
            .add("Department", r -> r.getDepartment())
            .add("Subject", Request::getSubject)
            .add("Requester", r -> r.getRequester().getFullName())
            .add("Status", Request::getStatus)
            .add("Submitted", Request::getSubmittedAt)
            .add("Overdue", r -> r.isOverdue() ? "Overdue" : "").build("The queue is empty");
    private final Label details = Ui.details("Select a request in the queue.");
    private final TableView<StatusHistoryEntry> history = new Ui.Cols<StatusHistoryEntry>()
            .add("When", StatusHistoryEntry::getChangedAt)
            .add("From", StatusHistoryEntry::getOldStatus)
            .add("To", StatusHistoryEntry::getNewStatus)
            .add("By", h -> h.getChangedBy())
            .add("Remarks", StatusHistoryEntry::getRemarks).build("");
    private final TextArea remarks = new TextArea();
    private final javafx.scene.control.Button review = button("Start review", () ->
            setStatusInReviewAndEnterPlannedActionRemarks(remarks.getText()));
    private final javafx.scene.control.Button resolve = primary("Mark resolved", () ->
            reopenRequestAndSetResolved(remarks.getText()));
    private final javafx.scene.control.Button reject = button("Reject", () -> rejectRequest(remarks.getText()));

    public RequestQueueView(UserAccount user) {
        super("Request Queue", user);
    }

    @Override
    protected void bindController() {
        controller = new RequestHandlingController(currentUser);
    }

    @Override
    public void show() {
        history.setPrefHeight(130);
        remarks.setPrefRowCount(3);
        remarks.setWrapText(true);
        remarks.setPromptText("Planned action, resolution, or the reason for rejecting (the requester sees this)");
        queue.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Request item, boolean empty) {
                super.updateItem(item, empty);
                getStyleClass().remove("row-alert");
                if (!empty && item != null && item.isOverdue()) {
                    getStyleClass().add("row-alert");
                }
            }
        });
        queue.getSelectionModel().selectedItemProperty().addListener((o, old, r) -> {
            if (r != null) {
                clearMessage();
                selectRequest(r.getTicketNumber());
            }
        });
        setContent(Ui.section("Open requests (highest priority first, then oldest)", queue,
                        Ui.bar(button("Refresh", this::openRequestQueue))),
                Ui.section("Request details", details, Ui.bar(button("Open attachment", this::openAttachment)), history),
                Ui.section("Update", remarks, Ui.bar(review, resolve, reject)));
        enableActions(null);
        openRequestQueue();
    }

    public void openRequestQueue() {
        attempt(() -> queue.getItems().setAll(controller.openRequestQueue()));
    }

    public void selectRequest(String ticketNumber) {
        attempt(() -> showDetails(controller.selectRequest(ticketNumber)));
    }

    private void showDetails(Request r) {
        enableActions(r);
        if (r == null) {
            details.setText("Select a request in the queue.");
            history.getItems().clear();
            return;
        }
        details.setText(r.getTicketNumber() + "  |  " + r.getRequestType() + "  |  " + r.getCategory() + "  |  "
                + Ui.fmt(r.getPriority()) + " priority" + (r.isConfidential() ? "  |  Confidential" : "")
                + (r.isOverdue() ? "  |  OVERDUE" : "") + "\n" + r.getSubject() + "\n" + r.getDescription()
                + "\nLocation: " + (r.getLocation() == null || r.getLocation().isBlank() ? "-" : r.getLocation())
                + "\nRequester: " + r.getRequester() + "\nAttachment: "
                + (r.getAttachments().isEmpty() ? "none" : r.getAttachments().get(0).toString())
                + "\nStatus: " + Ui.fmt(r.getStatus()));
        history.getItems().setAll(r.getStatusTimeline());
    }

    /** Only the status changes the request allows are offered. */
    private void enableActions(Request r) {
        review.setDisable(r == null || !r.canTransitionTo(RequestStatus.IN_REVIEW));
        resolve.setDisable(r == null || !r.canTransitionTo(RequestStatus.RESOLVED));
        reject.setDisable(r == null || !r.canTransitionTo(RequestStatus.REJECTED));
    }

    private void openAttachment() {
        Request r = controller.getCurrent();
        if (r == null || r.getAttachments().isEmpty()) {
            showError("The selected request has no attachment.");
            return;
        }
        RequestAttachment a = r.getAttachments().get(0);
        if (!Ui.openFile(a.getStorageReference())) {
            showError("The attachment is not available on this computer: " + a.getStorageReference());
        }
    }

    public void setStatusInReviewAndEnterPlannedActionRemarks(String remarks) {
        finish(() -> controller.setStatusInReviewAndEnterPlannedActionRemarks(remarks), "is now in review");
    }

    public void reopenRequestAndSetResolved(String resolutionRemarks) {
        finish(() -> controller.reopenRequestAndSetResolved(resolutionRemarks), "was resolved");
    }

    public void rejectRequest(String reason) {
        Request r = controller.getCurrent();
        if (r != null && confirm("Reject request " + r.getTicketNumber() + "?", "Reason: " + reason.trim())) {
            finish(() -> controller.rejectRequest(reason), "was rejected");
        }
    }

    private void finish(Supplier<OperationResult> operation, String outcome) {
        attempt(() -> {
            OperationResult result = operation.get();
            showDetails(controller.getCurrent());
            displayResult(result);
            if (result.isSuccess()) {
                remarks.clear();
                openRequestQueue();
                ok("Request " + result.getReference() + " " + outcome + ". The requester was notified.");
            }
        });
    }
}
