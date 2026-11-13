package optima.controller;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.ClaimDAO;
import optima.model.ClaimStatusHistory;
import optima.model.Employee;
import optima.model.ReimbursementClaim;
import optima.model.RequestAttachment;
import optima.model.UserAccount;
import optima.model.enums.RequestStatus;
import optima.service.ConfigurationManager;
import optima.service.FileStore;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.SequenceGenerator;
import optima.service.ValidationResult;

/** GRASP Controller for UC-09 Request Reimbursement (the claimant's side). */
public class ReimbursementController extends UseCaseController {
    private final ClaimDAO claimDAO = new ClaimDAO();
    private final ConfigurationManager cfg = ConfigurationManager.getInstance();
    private final SequenceGenerator seq = new SequenceGenerator();
    private ReimbursementClaim current;
    private File receiptFile;
    private boolean validated;

    public ReimbursementController(UserAccount currentUser) {
        super(currentUser);
    }

    public FormData openSelfServicePortalAndChooseNewReimbursementClaim() {
        requirePermission(Modules.REIMBURSEMENT, Modules.CREATE);
        current = null;
        validated = false;
        FormData form = new FormData();
        cfg.getValue("CLAIM_CATEGORIES");
        form.put("categories", cfg.getList("CLAIM_CATEGORIES"));
        form.put("limit", List.of(String.valueOf(cfg.getDecimal("CLAIM_LIMIT"))));
        form.put("windowDays", List.of(cfg.getInt("CLAIM_WINDOW_DAYS")));
        return form;
    }

    public ValidationResult enterClaimDetailsAndAttachReceipt(String category, LocalDate date, BigDecimal amount,
                                                              String description, File receipt) {
        requirePermission(Modules.REIMBURSEMENT, Modules.CREATE);
        Employee me = requireEmployee();
        validated = false;
        BigDecimal limit = cfg.getDecimal("CLAIM_LIMIT");
        int window = cfg.getInt("CLAIM_WINDOW_DAYS");
        ReimbursementClaim claim = me.prepareClaim(category, date, amount, description == null ? null : description.trim());
        if (receipt != null && receipt.isFile()) {
            claim.attachReceipt(receipt);
        }
        ValidationResult result = claim.validate(limit, window <= 0 ? 30 : window);
        if (result.isValid() && claimDAO.existsDuplicate(me.getEmployeeId(), date, amount, receipt.getName())) {
            result.addError("claim", "A claim for the same date, amount and receipt has already been submitted.");
        }
        if (result.isValid()) {
            current = claim;
            receiptFile = receipt;
            validated = true;
        } else {
            flagInvalidFields(result);
        }
        return result;
    }

    public OperationResult submitClaim() {
        requirePermission(Modules.REIMBURSEMENT, Modules.CREATE);
        if (!validated || current == null) {
            return OperationResult.fail("Enter and validate the claim details first.");
        }
        ReimbursementClaim claim = current;
        String claimNumber = seq.nextId("CLM");
        claim.assignNumber(claimNumber);
        RequestAttachment receipt = claim.getReceipt();
        receipt.setStorageReference(FileStore.store(receiptFile, receipt.getAttachmentId()));
        ClaimStatusHistory hist = (ClaimStatusHistory) claim.changeStatus(RequestStatus.PENDING, currentUser, "Submitted");
        claimDAO.saveWithHistory(claim, hist);
        notifier.notifyRole("Admin Manager", "New reimbursement claim " + claimNumber + " from "
                + claim.getRequester().getFullName() + " awaits verification.", claimNumber);
        validated = false;
        Map<String, Object> data = new HashMap<>();
        data.put("status", claim.getStatus());
        data.put("queue", "Admin Manager verification");
        return OperationResult.ok(claimNumber, data);
    }

    public List<ReimbursementClaim> openMyClaims() {
        requirePermission(Modules.REIMBURSEMENT, Modules.VIEW);
        return claimDAO.findByEmployee(requireEmployee().getEmployeeId());
    }

    public ReimbursementClaim openMyRequestsAndSelectClaim(String claimNumber) {
        requirePermission(Modules.REIMBURSEMENT, Modules.VIEW);
        ReimbursementClaim claim = claimDAO.findOwnByClaimNumber(claimNumber, requireEmployee().getEmployeeId());
        if (claim == null) {
            reportNotFound(); // ext. 7c: not this employee's claim
        }
        return claim;
    }
}
