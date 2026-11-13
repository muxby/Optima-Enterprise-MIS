package optima.ui;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import optima.controller.ReimbursementController;
import optima.model.ReimbursementClaim;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-09 Request Reimbursement. */
public class ReimbursementPortalView extends BaseView {
    private ReimbursementController controller;
    private final ComboBox<String> category = Ui.combo("Select category");
    private final DatePicker date = Ui.datePicker(LocalDate.now());
    private final TextField amount = new TextField();
    private final TextArea description = new TextArea();
    private final Label receiptLabel = Ui.note("No receipt attached");
    private File receipt;
    private final Label policy = Ui.note("");
    private final TableView<ReimbursementClaim> claims = new Ui.Cols<ReimbursementClaim>()
            .add("Claim", ReimbursementClaim::getClaimNumber)
            .add("Category", ReimbursementClaim::getExpenseCategory)
            .add("Expense date", ReimbursementClaim::getExpenseDate)
            .add("Amount", ReimbursementClaim::getAmount)
            .add("Status", c -> c.getStatus() == optima.model.enums.RequestStatus.RESOLVED ? "Paid" : Ui.fmt(c.getStatus()))
            .add("Approved", ReimbursementClaim::getApprovedAmount)
            .add("Voucher", ReimbursementClaim::getVoucherNumber).build("You have not submitted any claims");
    private final Label details = Ui.details("Select a claim to see its progress.");
    private boolean validated;

    public ReimbursementPortalView(UserAccount user) {
        super("My Reimbursements", user);
    }

    @Override
    protected void bindController() {
        controller = new ReimbursementController(currentUser);
    }

    @Override
    public void show() {
        description.setPrefRowCount(3);
        description.setWrapText(true);
        amount.setPromptText("For example 2500");
        GridPane form = Ui.form();
        Ui.row(form, "Expense category", category);
        Ui.row(form, "Expense date", date);
        Ui.row(form, "Amount (PKR)", amount);
        Ui.row(form, "Description", description);
        Ui.row(form, "Receipt", Ui.bar(button("Attach receipt...", this::chooseReceipt), receiptLabel));
        Tab create = new Tab("New claim", Ui.section("Reimbursement claim", policy, form,
                Ui.bar(primary("Submit claim", this::submit),
                        button("Clear", this::openSelfServicePortalAndChooseNewReimbursementClaim))));
        claims.getSelectionModel().selectedItemProperty().addListener((o, old, c) -> {
            if (c != null) {
                clearMessage();
                openMyRequestsAndSelectClaim(c.getClaimNumber());
            }
        });
        Tab mine = new Tab("My claims", new VBox(16,
                Ui.section("My claims", claims, Ui.bar(button("Refresh", this::refresh))),
                Ui.section("Progress", details)));
        TabPane tabs = new TabPane(create, mine);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setContent(tabs);
        openSelfServicePortalAndChooseNewReimbursementClaim();
        refresh();
    }

    private void chooseReceipt() {
        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Receipts", "*.pdf", "*.png", "*.jpg", "*.jpeg"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("All files", "*.*"));
        File file = chooser.showOpenDialog(root.getScene().getWindow());
        if (file != null) {
            setReceipt(file);
        }
    }

    /** Test hook: attach a receipt without the file chooser. */
    public void setReceipt(File file) {
        receipt = file;
        receiptLabel.setText(file == null ? "No receipt attached" : file.getName());
    }

    private void refresh() {
        attempt(() -> claims.getItems().setAll(controller.openMyClaims()));
    }

    public void openSelfServicePortalAndChooseNewReimbursementClaim() {
        attempt(() -> {
            FormData form = controller.openSelfServicePortalAndChooseNewReimbursementClaim();
            List<String> categories = form.list("categories");
            category.getItems().setAll(categories);
            category.setValue(null);
            date.setValue(LocalDate.now());
            amount.clear();
            description.clear();
            setReceipt(null);
            validated = false;
            policy.setText("Up to PKR " + Ui.fmt(Ui.decimal(String.valueOf(form.get("limit").get(0))))
                    + " per claim, within " + form.get("windowDays").get(0) + " days of the expense, with a receipt.");
        });
    }

    private void submit() {
        BigDecimal value = Ui.decimal(amount.getText());
        enterClaimDetailsAndAttachReceipt(category.getValue(), date.getValue(), value, description.getText(), receipt);
        if (validated && confirm("Submit this claim?", category.getValue() + " expense of " + Ui.money(value) + " on "
                + Ui.fmt(date.getValue()) + "\nReceipt: " + receipt.getName()
                + "\n\nThe Admin Manager verifies it first, then the Finance Manager approves and pays it.")) {
            submitClaim();
        }
    }

    public void enterClaimDetailsAndAttachReceipt(String category, LocalDate date, BigDecimal amount, String description,
                                                  File receipt) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterClaimDetailsAndAttachReceipt(category, date, amount, description, receipt);
            displayResult(result);
            validated = result.isValid();
        });
    }

    public void submitClaim() {
        attempt(() -> {
            OperationResult result = controller.submitClaim();
            displayResult(result);
            if (result.isSuccess()) {
                openSelfServicePortalAndChooseNewReimbursementClaim();
                refresh();
                ok("Claim " + result.getReference() + " was submitted for verification.");
            }
        });
    }

    public void openMyRequestsAndSelectClaim(String claimNumber) {
        attempt(() -> {
            ReimbursementClaim c = controller.openMyRequestsAndSelectClaim(claimNumber);
            if (c == null) {
                details.setText("This claim could not be found.");
                return;
            }
            StringBuilder b = new StringBuilder(c.getClaimNumber() + "  |  " + c.getExpenseCategory() + "  |  "
                    + Ui.money(c.getAmount()) + "\n" + c.getDescription());
            if (c.getApprovedAmount() != null) {
                b.append("\nApproved: ").append(Ui.money(c.getApprovedAmount()));
            }
            if (c.getVoucherNumber() != null) {
                b.append("  |  Paid by voucher ").append(c.getVoucherNumber());
            }
            if (c.getRemarks() != null) {
                b.append("\nRemarks: ").append(c.getRemarks().replace("\n", "; "));
            }
            b.append("\n");
            for (StatusHistoryEntry h : c.getStatusTimeline()) {
                b.append("\n").append(Ui.fmt(h.getChangedAt())).append("   ").append(Ui.fmt(h.getNewStatus()))
                        .append(h.getRemarks() == null ? "" : "   " + h.getRemarks());
            }
            details.setText(b.toString());
        });
    }
}
