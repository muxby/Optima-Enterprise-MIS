package optima.controller;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.ClaimDAO;
import optima.model.ClaimVerification;
import optima.model.PettyCashTransaction;
import optima.model.ReimbursementClaim;
import optima.model.UserAccount;
import optima.model.enums.RequestStatus;
import optima.service.ConfigurationManager;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** GRASP Controller for UC-10 Process Reimbursement Claim (Admin Manager, then Finance Manager). */
public class ClaimProcessingController extends UseCaseController {
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final PettyCashController pcc;
    private ReimbursementClaim current;
    private List<ReimbursementClaim> monthClaims = new ArrayList<>();

    public ClaimProcessingController(UserAccount currentUser) {
        super(currentUser);
        this.pcc = new PettyCashController(currentUser);
    }

    /** True for the Finance Manager (may approve and pay); false for the Admin Manager (verifies). */
    public boolean isFinanceStage() {
        return checkPermission(Modules.CLAIM_PROCESSING, Modules.APPROVE);
    }

    // ---- Admin Manager ------------------------------------------------------------------------

    public List<ReimbursementClaim> openClaimsVerificationQueue() {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.VIEW);
        return claimDAO.findPendingForVerification();
    }

    public ReimbursementClaim selectClaimAndReviewReceipt(String claimNumber) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.VIEW);
        current = claimDAO.findByClaimNumber(claimNumber);
        if (current == null) {
            reportNotFound();
            return null;
        }
        current.getReceipt();
        return current;
    }

    public OperationResult verifyOfficialExpenseAndForwardToFinance(String remarks) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.UPDATE);
        if (current == null) {
            return OperationResult.fail("Select a claim first.");
        }
        if (isFinanceStage()) {
            return OperationResult.fail("The first verification is done by the Admin Manager.");
        }
        if (current.getStatus() != RequestStatus.PENDING) {
            return OperationResult.fail("Only a pending claim can be verified and forwarded.");
        }
        if (blank(remarks)) {
            return OperationResult.fail("Verification remarks are required.");
        }
        tx.begin();
        try {
            ClaimVerification ver = current.addVerification("ADMIN", currentUser, "FORWARDED", remarks.trim());
            current.changeStatus(RequestStatus.IN_REVIEW, currentUser, remarks.trim());
            current.addRemark("Admin: " + remarks.trim());
            claimDAO.saveVerification(ver);
            claimDAO.update(current);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            current = null;
            throw e;
        }
        notifier.notifyRole("Finance Manager", "Claim " + current.getNumber() + " was verified and forwarded for approval.",
                current.getNumber());
        audit.record(currentUser, "VERIFY_CLAIM", "ReimbursementClaim", current.getNumber());
        return OperationResult.ok(current.getNumber(), Map.of("status", current.getStatus()));
    }

    /** Rejection at either stage (extension flow); the claimant is notified with the reason. */
    public OperationResult rejectClaim(String reason) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.UPDATE);
        if (current == null) {
            return OperationResult.fail("Select a claim first.");
        }
        if (blank(reason)) {
            return OperationResult.fail("A reason is required to reject a claim.");
        }
        if (!current.canTransitionTo(RequestStatus.REJECTED) || current.getVoucher() != null) {
            return OperationResult.fail("This claim can no longer be rejected.");
        }
        current.addVerification(isFinanceStage() ? "FINANCE" : "ADMIN", currentUser, "REJECTED", reason.trim());
        current.changeStatus(RequestStatus.REJECTED, currentUser, reason.trim());
        current.addRemark("Rejected: " + reason.trim());
        claimDAO.update(current);
        notifier.notifyUser(current.getRequester().getAccount(), "Your claim " + current.getNumber() + " was rejected: "
                + reason.trim(), current.getNumber());
        audit.record(currentUser, "REJECT_CLAIM", "ReimbursementClaim", current.getNumber());
        return OperationResult.ok(current.getNumber(), Map.of("status", current.getStatus()));
    }

    // ---- Finance Manager ----------------------------------------------------------------------

    public List<ReimbursementClaim> openFinanceQueue() {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.VIEW);
        return claimDAO.findFinanceQueue();
    }

    public ReimbursementClaim selectClaimInFinanceQueue(String claimNumber) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.VIEW);
        current = claimDAO.findByClaimNumber(claimNumber);
        if (current == null) {
            reportNotFound();
            monthClaims = new ArrayList<>();
            return null;
        }
        monthClaims = claimDAO.findMonthlyClaims(current.getRequester().getEmployeeId(),
                YearMonth.from(current.getExpenseDate()));
        return current;
    }

    /** The claimant's other claims in the month of the selected claim. */
    public List<ReimbursementClaim> getMonthClaims() {
        return monthClaims;
    }

    public BigDecimal getPolicyLimit() {
        return ConfigurationManager.getInstance().getDecimal("CLAIM_LIMIT");
    }

    public ValidationResult verifyReceiptAndChooseApprove(BigDecimal approvedAmount, String remarks) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.APPROVE);
        ValidationResult result = new ValidationResult();
        if (current == null) {
            result.addError("claim", "Select a claim first.");
            return result;
        }
        boolean samePerson = current.isVerifiedBy(currentUser);
        if (samePerson) {
            result.addError("approver", "The person who verified a claim cannot also approve it (two-person rule).");
        }
        if (current.getStatus() != RequestStatus.IN_REVIEW) {
            result.addError("claim", "Only a claim forwarded by the Admin Manager can be approved.");
        } else if (current.isApproved()) {
            result.addError("claim", "This claim is already approved and awaits payment.");
        }
        if (approvedAmount == null || approvedAmount.signum() <= 0) {
            result.addError("approvedAmount", "Enter the approved amount.");
        } else if (approvedAmount.compareTo(current.getAmount()) > 0) {
            result.addError("approvedAmount", "The approved amount cannot be above the claimed amount of "
                    + current.getAmount().toPlainString() + ".");
        }
        if (!result.isValid()) {
            refuseApproval(result.toString());
            return result;
        }
        current.approve(approvedAmount, currentUser, remarks);
        claimDAO.update(current);
        audit.record(currentUser, "APPROVE_CLAIM", "ReimbursementClaim", current.getNumber(),
                "Approved " + approvedAmount.toPlainString());
        return result;
    }

    private void refuseApproval(String reason) {
        report(reason);
    }

    public OperationResult recordPettyCashPayment(String claimNumber, BigDecimal approvedAmount) {
        requirePermission(Modules.CLAIM_PROCESSING, Modules.APPROVE);
        if (current == null || !current.getNumber().equals(claimNumber)) {
            current = claimDAO.findByClaimNumber(claimNumber);
        }
        if (current == null) {
            reportNotFound();
            return OperationResult.fail(getLastMessage());
        }
        if (!current.isApproved() || current.getStatus() != RequestStatus.IN_REVIEW) {
            return OperationResult.fail("Approve the claim before recording its payment.");
        }
        if (approvedAmount == null || current.getApprovedAmount().compareTo(approvedAmount) != 0) {
            return OperationResult.fail("The payment must equal the approved amount of "
                    + current.getApprovedAmount().toPlainString() + ".");
        }
        ReimbursementClaim claim = current;
        PettyCashTransaction txn;
        tx.begin();
        try {
            txn = pcc.payApprovedClaim(claim);
            if (txn != null) {
                claim.linkVoucher(txn);
                claimDAO.update(claim);
            }
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            current = null;
            throw e;
        }
        if (txn == null) {
            // ext. 6a: insufficient petty cash - the claim stays approved until the fund is replenished
            claim.addRemark("Approved - awaiting petty cash replenishment");
            claimDAO.update(claim);
            return OperationResult.fail("Petty cash is insufficient to pay this claim. It stays approved and can be "
                    + "paid after the fund is replenished.");
        }
        pcc.completePayout(txn);
        notifier.notifyUser(claim.getRequester().getAccount(), "Your claim " + claimNumber + " was paid: PKR "
                + claim.getApprovedAmount().toPlainString() + ", voucher " + txn.getVoucherNumber() + ".", claimNumber);
        Map<String, Object> data = new HashMap<>();
        data.put("voucherNumber", txn.getVoucherNumber());
        data.put("status", claim.getStatus());
        data.put("newBalance", txn.getBalanceAfter());
        return OperationResult.ok(claimNumber, data);
    }

    public ReimbursementClaim getCurrent() {
        return current;
    }
}
