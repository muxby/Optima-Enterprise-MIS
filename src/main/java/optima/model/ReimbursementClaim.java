package optima.model;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import optima.model.enums.RequestStatus;
import optima.service.ValidationResult;

/** GRASP Information Expert + Creator: validates itself and composes its ClaimVerification records. */
public class ReimbursementClaim extends WorkflowRequest {
    private String expenseCategory;
    private LocalDate expenseDate;
    private BigDecimal amount;
    private String description;
    private BigDecimal approvedAmount;
    private String remarks;
    private UserAccount approver;
    private PettyCashTransaction voucher;
    private final List<ClaimVerification> verifications = new ArrayList<>();

    public ReimbursementClaim(String category, LocalDate date, BigDecimal amount, String description) {
        this.expenseCategory = category;
        this.expenseDate = date;
        this.amount = amount;
        this.description = description;
    }

    public RequestAttachment attachReceipt(File file) {
        attachments.clear();
        return attach(file);
    }

    public RequestAttachment getReceipt() {
        return attachments.isEmpty() ? null : attachments.get(0);
    }

    public ValidationResult validate(BigDecimal limit, int windowDays) {
        ValidationResult result = new ValidationResult();
        if (expenseCategory == null || expenseCategory.isBlank()) {
            result.addError("category", "Select an expense category.");
        }
        if (amount == null || amount.signum() <= 0) {
            result.addError("amount", "Amount must be greater than zero.");
        } else if (limit != null && amount.compareTo(limit) > 0) {
            result.addError("amount", "Amount exceeds the claim limit of " + limit.toPlainString() + ".");
        }
        if (expenseDate == null) {
            result.addError("date", "Expense date is required.");
        } else if (expenseDate.isAfter(LocalDate.now())) {
            result.addError("date", "Expense date cannot be in the future.");
        } else if (expenseDate.isBefore(LocalDate.now().minusDays(windowDays))) {
            result.addError("date", "Expense is older than the " + windowDays + "-day claim window.");
        }
        if (description == null || description.isBlank()) {
            result.addError("description", "Description is required.");
        }
        if (getReceipt() == null) {
            result.addError("receipt", "A receipt must be attached.");
        }
        return result;
    }

    public void assignNumber(String claimNumber) {
        this.number = claimNumber;
    }

    public ClaimVerification addVerification(String stage, UserAccount verifier, String decision, String remarks) {
        ClaimVerification v = new ClaimVerification(stage, verifier, decision, remarks);
        v.setClaimNumber(number);
        verifications.add(v);
        return v;
    }

    /** Two-person rule: true when this user already verified the claim at the admin stage. */
    public boolean isVerifiedBy(UserAccount user) {
        return verifications.stream().anyMatch(v -> "ADMIN".equals(v.getVerificationStage())
                && v.getVerifier() != null && v.getVerifier().getUsername().equalsIgnoreCase(user.getUsername()));
    }

    public void approve(BigDecimal amount, UserAccount approver, String remarks) {
        if (status != RequestStatus.IN_REVIEW) {
            throw new IllegalStateException("Only a claim that is in review can be approved.");
        }
        if (amount == null || amount.signum() <= 0 || amount.compareTo(this.amount) > 0) {
            throw new IllegalArgumentException("Approved amount must be positive and not above the claimed amount.");
        }
        this.approvedAmount = amount;
        this.approver = approver;
        addVerification("FINANCE", approver, "APPROVED", remarks);
        addRemark("Approved " + amount.toPlainString() + (remarks == null || remarks.isBlank() ? "" : " - " + remarks));
    }

    public boolean isApproved() {
        return approvedAmount != null;
    }

    public void linkVoucher(PettyCashTransaction txn) {
        this.voucher = txn;
        changeStatus(RequestStatus.RESOLVED, approver, "Paid by voucher " + txn.getVoucherNumber());
    }

    public void addRemark(String text) {
        this.remarks = (remarks == null || remarks.isBlank()) ? text : remarks + "\n" + text;
    }

    @Override
    protected StatusHistoryEntry createHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by,
                                               String remarks) {
        return new ClaimStatusHistory(oldStatus, newStatus, by);
    }

    public String getClaimNumber() {
        return number;
    }

    public String getVoucherNumber() {
        return voucher == null ? null : voucher.getVoucherNumber();
    }

    public String getExpenseCategory() { return expenseCategory; } public void setExpenseCategory(String v) { this.expenseCategory = v; }
    public LocalDate getExpenseDate() { return expenseDate; } public void setExpenseDate(LocalDate v) { this.expenseDate = v; }
    public BigDecimal getAmount() { return amount; } public void setAmount(BigDecimal v) { this.amount = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
    public BigDecimal getApprovedAmount() { return approvedAmount; } public void setApprovedAmount(BigDecimal v) { this.approvedAmount = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public UserAccount getApprover() { return approver; } public void setApprover(UserAccount v) { this.approver = v; }
    public PettyCashTransaction getVoucher() { return voucher; } public void setVoucher(PettyCashTransaction v) { this.voucher = v; }
    public List<ClaimVerification> getVerifications() { return verifications; }
}
