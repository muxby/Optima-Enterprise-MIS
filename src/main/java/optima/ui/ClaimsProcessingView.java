package optima.ui;

import java.math.BigDecimal;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import optima.controller.ClaimProcessingController;
import optima.model.ClaimVerification;
import optima.model.ReimbursementClaim;
import optima.model.RequestAttachment;
import optima.model.UserAccount;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-10 Process Reimbursement Claim; one view shared by the Admin and the Finance Manager. */
public class ClaimsProcessingView extends BaseView {
    private ClaimProcessingController controller;
    private boolean finance;
    private final TableView<ReimbursementClaim> queue = new Ui.Cols<ReimbursementClaim>()
            .add("Claim", ReimbursementClaim::getClaimNumber)
            .add("Employee", c -> c.getRequester().getFullName())
            .add("Department", c -> c.getDepartment())
            .add("Category", ReimbursementClaim::getExpenseCategory)
            .add("Expense date", ReimbursementClaim::getExpenseDate)
            .add("Claimed", ReimbursementClaim::getAmount)
            .add("Approved", ReimbursementClaim::getApprovedAmount)
            .add("Submitted", ReimbursementClaim::getSubmittedAt).build("No claims are waiting");
    private final Label details = Ui.details("Select a claim in the queue.");
    private final TextArea remarks = new TextArea();
    private final TextField approvedAmount = new TextField();
    private Button forward;
    private Button approve;
    private Button pay;
    private Button reject;

    public ClaimsProcessingView(UserAccount user) {
        super("Claims Processing", user);
    }

    @Override
    protected void bindController() {
        controller = new ClaimProcessingController(currentUser);
    }

    @Override
    public void show() {
        finance = controller.isFinanceStage();
        remarks.setPrefRowCount(3);
        remarks.setWrapText(true);
        remarks.setPromptText("Remarks (required to verify or reject; the employee sees them)");
        approvedAmount.setPromptText("Approved amount");
        forward = primary("Verify and send to Finance", () -> verifyOfficialExpenseAndForwardToFinance(remarks.getText()));
        approve = primary("Approve", () -> verifyReceiptAndChooseApprove(Ui.decimal(approvedAmount.getText()), remarks.getText()));
        pay = primary("Pay from petty cash", this::payClaim);
        reject = button("Reject", this::rejectClaim);
        queue.getSelectionModel().selectedItemProperty().addListener((o, old, c) -> {
            if (c != null) {
                clearMessage();
                if (finance) {
                    selectClaimInFinanceQueue(c.getClaimNumber());
                } else {
                    selectClaimAndReviewReceipt(c.getClaimNumber());
                }
            }
        });
        javafx.scene.Node actions = finance
                ? Ui.bar(new Label("Approved amount (PKR)"), approvedAmount, approve, pay, reject)
                : Ui.bar(forward, reject);
        setContent(Ui.section(finance ? "Claims verified by the Admin Manager" : "Claims waiting for verification (oldest first)",
                        queue, Ui.bar(button("Refresh", this::openClaimsVerificationQueue))),
                Ui.section("Claim", details, Ui.bar(button("Open receipt", this::openReceipt))),
                Ui.section(finance ? "Approve and pay" : "Verify", remarks, actions));
        enableActions(null);
        openClaimsVerificationQueue();
    }

    private void enableActions(ReimbursementClaim c) {
        boolean none = c == null;
        forward.setDisable(none);
        reject.setDisable(none);
        approve.setDisable(none || c.isApproved());
        approvedAmount.setDisable(none || c.isApproved());
        pay.setDisable(none || !c.isApproved());
    }

    public void openClaimsVerificationQueue() {
        attempt(() -> {
            queue.getItems().setAll(finance ? controller.openFinanceQueue() : controller.openClaimsVerificationQueue());
            details.setText("Select a claim in the queue.");
            enableActions(null);
        });
    }

    public void selectClaimAndReviewReceipt(String claimNumber) {
        attempt(() -> showDetails(controller.selectClaimAndReviewReceipt(claimNumber)));
    }

    public void selectClaimInFinanceQueue(String claimNumber) {
        attempt(() -> {
            ReimbursementClaim c = controller.selectClaimInFinanceQueue(claimNumber);
            showDetails(c);
            if (c != null) {
                BigDecimal monthTotal = controller.getMonthClaims().stream().map(ReimbursementClaim::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                details.setText(details.getText() + "\nPolicy limit per claim: " + Ui.money(controller.getPolicyLimit())
                        + "\nThis employee's claims in the same month: " + controller.getMonthClaims().size()
                        + ", total " + Ui.money(monthTotal));
                approvedAmount.setText(c.getApprovedAmount() != null ? c.getApprovedAmount().toPlainString()
                        : c.getAmount().toPlainString());
            }
        });
    }

    private void showDetails(ReimbursementClaim c) {
        enableActions(c);
        if (c == null) {
            details.setText("This claim could not be found.");
            return;
        }
        StringBuilder b = new StringBuilder(c.getClaimNumber() + "  |  " + c.getRequester() + "  |  "
                + (c.isApproved() ? "Approved " + Ui.money(c.getApprovedAmount()) + ", waiting for payment" : Ui.fmt(c.getStatus()))
                + "\n" + c.getExpenseCategory() + " on " + Ui.fmt(c.getExpenseDate()) + ": " + Ui.money(c.getAmount())
                + "\n" + c.getDescription() + "\nReceipt: " + (c.getReceipt() == null ? "none" : c.getReceipt()));
        for (ClaimVerification v : c.getVerifications()) {
            b.append("\n").append(v.getVerificationStage().equals("ADMIN") ? "Admin" : "Finance").append(" ")
                    .append(v.getDecision().toLowerCase()).append(" by ").append(v.getVerifier()).append(" on ")
                    .append(Ui.fmt(v.getVerifiedAt())).append(v.getRemarks() == null ? "" : ": " + v.getRemarks());
        }
        details.setText(b.toString());
    }

    private void openReceipt() {
        ReimbursementClaim c = controller.getCurrent();
        RequestAttachment receipt = c == null ? null : c.getReceipt();
        if (receipt == null) {
            showError("Select a claim first.");
        } else if (!Ui.openFile(receipt.getStorageReference())) {
            showError("The receipt file is not available on this computer: " + receipt.getStorageReference());
        }
    }

    public void verifyOfficialExpenseAndForwardToFinance(String remarks) {
        attempt(() -> {
            OperationResult result = controller.verifyOfficialExpenseAndForwardToFinance(remarks);
            displayResult(result);
            if (result.isSuccess()) {
                done("Claim " + result.getReference() + " was verified and sent to the Finance Manager.");
            }
        });
    }

    public void verifyReceiptAndChooseApprove(BigDecimal approvedAmount, String remarks) {
        attempt(() -> {
            ValidationResult result = controller.verifyReceiptAndChooseApprove(approvedAmount, remarks);
            displayResult(result);
            if (result.isValid()) {
                showDetails(controller.getCurrent());
                ok("Approved " + Ui.money(approvedAmount) + ". Choose Pay from petty cash to pay the employee.");
            }
        });
    }

    private void payClaim() {
        ReimbursementClaim c = controller.getCurrent();
        if (c != null && confirm("Pay " + Ui.money(c.getApprovedAmount()) + " to " + c.getRequester().getFullName() + "?",
                "A petty cash voucher is recorded and the claim is closed as paid.")) {
            recordPettyCashPayment(c.getClaimNumber(), c.getApprovedAmount());
        }
    }

    public void recordPettyCashPayment(String claimNumber, BigDecimal approvedAmount) {
        attempt(() -> {
            OperationResult result = controller.recordPettyCashPayment(claimNumber, approvedAmount);
            displayResult(result);
            if (result.isSuccess()) {
                done("Claim " + claimNumber + " was paid with voucher " + result.get("voucherNumber")
                        + ". Petty cash balance: " + Ui.money(result.get("newBalance")) + ". The employee was notified.");
            }
        });
    }

    private void rejectClaim() {
        ReimbursementClaim c = controller.getCurrent();
        if (c != null && !remarks.getText().isBlank()
                && !confirm("Reject claim " + c.getClaimNumber() + "?", "Reason: " + remarks.getText().trim())) {
            return;
        }
        OperationResult result = controller.rejectClaim(remarks.getText());
        displayResult(result);
        if (result.isSuccess()) {
            done("Claim " + result.getReference() + " was rejected. The employee was notified.");
        }
    }

    private void done(String message) {
        remarks.clear();
        approvedAmount.clear();
        openClaimsVerificationQueue();
        ok(message);
    }
}
