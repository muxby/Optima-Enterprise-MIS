package optima.controller;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.adapter.IPrintService;
import optima.adapter.JavaPrintServiceAdapter;
import optima.adapter.PrintDocument;
import optima.dao.DepartmentDAO;
import optima.dao.PettyCashDAO;
import optima.model.Department;
import optima.model.PettyCashFund;
import optima.model.PettyCashTransaction;
import optima.model.ReimbursementClaim;
import optima.model.UserAccount;
import optima.model.enums.TransactionType;
import optima.service.ConfigurationManager;
import optima.service.FileStore;
import optima.service.FormData;
import optima.service.OperationResult;
import optima.service.SequenceGenerator;
import optima.service.ValidationResult;

/** GRASP Controller for UC-11 Record Petty Cash Transaction and the Claim Payout extension of UC-10. */
public class PettyCashController extends UseCaseController {
    private final PettyCashDAO pettyCashDAO = new PettyCashDAO();
    private final SequenceGenerator seq = new SequenceGenerator();
    private final IPrintService printer = new JavaPrintServiceAdapter();
    private PettyCashFund fund;
    private TransactionType type;
    private Map<String, Object> draft;
    private BigDecimal resultingBalance;
    private List<Department> departments = List.of();

    public PettyCashController(UserAccount currentUser) {
        super(currentUser);
    }

    public PettyCashFund openPettyCashModule() {
        requirePermission(Modules.PETTY_CASH, Modules.VIEW);
        fund = pettyCashDAO.loadFund();
        return fund;
    }

    public List<PettyCashTransaction> getRecentTransactions() {
        requirePermission(Modules.PETTY_CASH, Modules.VIEW);
        return pettyCashDAO.findRecent(25);
    }

    public FormData chooseNewTransactionAndType(TransactionType type) {
        requirePermission(Modules.PETTY_CASH, Modules.CREATE);
        if (!allowedTypesFor(currentUser).contains(type)) {
            throw new SecurityException("Your role may only record: " + allowedTypesFor(currentUser) + ".");
        }
        this.type = type;
        this.draft = null;
        departments = new DepartmentDAO().findAllActive();
        FormData form = new FormData();
        form.put("types", allowedTypesFor(currentUser));
        form.put("categories", ConfigurationManager.getInstance().getList("PETTY_CASH_CATEGORIES"));
        form.put("departments", departments);
        return form;
    }

    /** ext. 3b: only the Finance Manager may replenish the fund; the Admin Manager records disbursements. */
    private List<TransactionType> allowedTypesFor(UserAccount user) {
        return user.getRole().grants(Modules.PETTY_CASH, Modules.APPROVE)
                ? List.of(TransactionType.DISBURSEMENT, TransactionType.REPLENISHMENT)
                : List.of(TransactionType.DISBURSEMENT);
    }

    public List<TransactionType> getAllowedTypes() {
        return allowedTypesFor(currentUser);
    }

    /** department is a department name. For a replenishment only date, amount and description are needed. */
    public ValidationResult enterTransaction(LocalDate date, BigDecimal amount, String category, String department,
                                             String payee, String description, String billReference) {
        requirePermission(Modules.PETTY_CASH, Modules.CREATE);
        draft = null;
        resultingBalance = null;
        ValidationResult result = new ValidationResult();
        if (type == null) {
            result.addError("type", "Choose the transaction type first.");
            return result;
        }
        fund = pettyCashDAO.loadFund();
        Department dept = departments.stream().filter(d -> d.getDepartmentName().equalsIgnoreCase(
                String.valueOf(department).trim())).findFirst().orElse(null);
        if (amount == null || amount.signum() <= 0) {
            result.addError("amount", "Amount must be greater than zero.");
        } else if (type == TransactionType.DISBURSEMENT) {
            boolean ok = fund.canDisburse(amount);
            if (!ok && amount.compareTo(fund.getSingleTransactionLimit()) > 0) {
                result.addError("amount", "Exceeds the single-transaction limit of "
                        + fund.getSingleTransactionLimit().toPlainString() + ".");
            } else if (!ok) {
                result.addError("amount", "Exceeds the current balance of " + fund.getCurrentBalance().toPlainString() + ".");
            }
        } else if (!fund.canReplenish(amount)) {
            result.addError("amount", "The balance may not exceed the float limit of "
                    + fund.getFloatLimit().toPlainString() + ".");
        }
        if (!validateFields(date, billReference)) {
            if (date == null) {
                result.addError("date", "Transaction date is required.");
            } else if (date.isAfter(LocalDate.now())) {
                result.addError("date", "Transaction date cannot be in the future.");
            } else {
                result.addError("billReference", "A bill / receipt reference is required for a disbursement.");
            }
        }
        if (blank(description)) {
            result.addError("description", "A description is required.");
        }
        if (type == TransactionType.DISBURSEMENT) {
            if (blank(category)) {
                result.addError("category", "Select a category.");
            }
            if (dept == null) {
                result.addError("department", "Select the department to charge.");
            }
            if (blank(payee)) {
                result.addError("payee", "Enter the payee.");
            }
        }
        if (!result.isValid()) {
            flagInvalidFields(result);
            return result;
        }
        resultingBalance = type == TransactionType.DISBURSEMENT ? fund.previewBalance(amount)
                : fund.getCurrentBalance().add(amount);
        draft = new HashMap<>();
        draft.put("date", date);
        draft.put("amount", amount);
        draft.put("category", type == TransactionType.DISBURSEMENT ? category : "Replenishment");
        draft.put("department", dept);
        draft.put("payee", blank(payee) ? null : payee.trim());
        draft.put("description", description.trim());
        draft.put("billReference", blank(billReference) ? null : billReference.trim());
        return result;
    }

    /** Voucher preview: the balance after the validated transaction. */
    public BigDecimal getResultingBalance() {
        return resultingBalance;
    }

    private boolean validateFields(LocalDate date, String billReference) {
        if (date == null || date.isAfter(LocalDate.now())) {
            return false;
        }
        return type != TransactionType.DISBURSEMENT || !blank(billReference);
    }

    public OperationResult confirmTransaction() {
        requirePermission(Modules.PETTY_CASH, Modules.CREATE);
        if (draft == null || type == null) {
            return OperationResult.fail("Enter and validate the transaction first.");
        }
        BigDecimal amount = (BigDecimal) draft.get("amount");
        PettyCashTransaction txn;
        tx.begin();
        try {
            fund = pettyCashDAO.lockFund();
            boolean possible = type == TransactionType.DISBURSEMENT ? fund.canDisburse(amount) : fund.canReplenish(amount);
            if (!possible) {
                tx.rollback();
                draft = null;
                return OperationResult.fail("The fund balance changed in the meantime (now "
                        + fund.getCurrentBalance().toPlainString() + "). Enter the transaction again.");
            }
            String voucherNo = seq.nextId("PCV");
            txn = type == TransactionType.DISBURSEMENT ? fund.recordDisbursement(voucherNo, draft, currentUser)
                    : fund.recordReplenishment(voucherNo, draft, currentUser);
            pettyCashDAO.saveTransaction(txn);
            pettyCashDAO.updateFund(fund);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        draft = null;
        Map<String, Object> data = afterCommit(txn);
        return OperationResult.ok(txn.getVoucherNumber(), data);
    }

    /** True when the signed-in user may reverse transactions (Finance Manager). */
    public boolean canReverse() {
        return checkPermission(Modules.PETTY_CASH, Modules.APPROVE);
    }

    /** Cancels a recorded disbursement or replenishment with an opposite REVERSAL entry. */
    public OperationResult reverseTransaction(String voucherNumber, String reason) {
        requirePermission(Modules.PETTY_CASH, Modules.APPROVE);
        if (blank(reason)) {
            return OperationResult.fail("A reason is required to reverse a transaction.");
        }
        PettyCashTransaction original = pettyCashDAO.findById(voucherNumber);
        if (original == null) {
            reportNotFound();
            return OperationResult.fail(getLastMessage());
        }
        if (original.getTransactionType() == TransactionType.REVERSAL) {
            return OperationResult.fail("A reversal cannot be reversed.");
        }
        if ("Claim Payout".equals(original.getCategory())) {
            return OperationResult.fail("A claim payout cannot be reversed here because the claim is already closed as paid.");
        }
        if (pettyCashDAO.existsReversalOf(voucherNumber)) {
            return OperationResult.fail("Voucher " + voucherNumber + " has already been reversed.");
        }
        PettyCashTransaction txn;
        tx.begin();
        try {
            fund = pettyCashDAO.lockFund();
            if (pettyCashDAO.existsReversalOf(voucherNumber)) {
                tx.rollback();
                return OperationResult.fail("Voucher " + voucherNumber + " has already been reversed.");
            }
            if (original.getTransactionType() == TransactionType.REPLENISHMENT
                    && original.getAmount().compareTo(fund.getCurrentBalance()) > 0) {
                tx.rollback();
                return OperationResult.fail("The balance is too low to reverse this replenishment.");
            }
            txn = fund.recordReversal(seq.nextId("PCV"), original, reason.trim(), currentUser);
            pettyCashDAO.saveTransaction(txn);
            pettyCashDAO.updateFund(fund);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        return OperationResult.ok(txn.getVoucherNumber(), afterCommit(txn));
    }

    /** Audit entry, low-balance alert and voucher printing (PDF when the printer is offline, ext. 9a). */
    private Map<String, Object> afterCommit(PettyCashTransaction txn) {
        String voucherNo = txn.getVoucherNumber();
        audit.record(currentUser, "PETTY_CASH", "PettyCashTransaction", voucherNo, txn.describe());
        if (fund.isBelowThreshold()) {
            notifier.notifyRole("Finance Manager", "Petty cash balance is low: PKR "
                    + fund.getCurrentBalance().toPlainString() + " after voucher " + voucherNo + ".", voucherNo);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("newBalance", fund.getCurrentBalance());
        data.put("lowBalance", fund.isBelowThreshold());
        PrintDocument voucher = txn.toPrintDocument();
        boolean printed = printer.print(voucher);
        data.put("printed", printed);
        if (!printed) {
            try {
                File file = printer.saveAsPdf(voucher, new File(FileStore.directory("vouchers"), voucherNo + ".pdf").getPath());
                data.put("file", file.getAbsolutePath());
            } catch (RuntimeException e) {
                data.put("printError", e.getMessage());
            }
        }
        return data;
    }

    /**
     * «extend» Claim Payout: pays an approved claim from the fund inside the caller's transaction.
     * Returns null (after rolling back) when the fund cannot cover the approved amount.
     * The caller invokes completePayout(txn) after its own commit.
     */
    public PettyCashTransaction payApprovedClaim(ReimbursementClaim claim) {
        tx.begin();
        try {
            fund = pettyCashDAO.lockFund();
            BigDecimal amount = claim.getApprovedAmount();
            if (amount == null || !fund.canDisburse(amount)) {
                tx.rollback();
                return null;
            }
            Map<String, Object> details = new HashMap<>();
            details.put("date", LocalDate.now());
            details.put("amount", amount);
            details.put("category", "Claim Payout");
            details.put("department", claim.getDepartment());
            details.put("payee", claim.getRequester().getFullName());
            details.put("payeeEmployee", claim.getRequester());
            details.put("description", "Reimbursement of claim " + claim.getNumber());
            details.put("billReference", claim.getNumber());
            PettyCashTransaction txn = fund.recordDisbursement(seq.nextId("PCV"), details, currentUser);
            pettyCashDAO.saveTransaction(txn);
            pettyCashDAO.updateFund(fund);
            tx.commit();
            return txn;
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
    }

    public Map<String, Object> completePayout(PettyCashTransaction txn) {
        return afterCommit(txn);
    }
}
