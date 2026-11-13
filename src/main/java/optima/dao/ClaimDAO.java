package optima.dao;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;

import optima.model.ClaimStatusHistory;
import optima.model.ClaimVerification;
import optima.model.Employee;
import optima.model.PettyCashTransaction;
import optima.model.ReimbursementClaim;
import optima.model.StatusHistoryEntry;
import optima.model.UserAccount;
import optima.model.enums.RequestStatus;
import optima.model.enums.TransactionType;

public class ClaimDAO extends WorkflowRepository<ReimbursementClaim> {
    public ClaimDAO() {
        super("reimbursement_claim", "claim_number", "claim_status_history");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, e.full_name as claimant_name, u.username as claimant_username, d.department_name, "
                + "d.department_code from reimbursement_claim t join employee e on e.employee_id = t.claimant_id "
                + "left join department d on d.department_id = t.department_id "
                + "left join user_account u on u.employee_id = t.claimant_id";
    }

    @Override
    protected ReimbursementClaim mapRow(ResultSet rs) throws SQLException {
        ReimbursementClaim c = new ReimbursementClaim(rs.getString("expense_category"), date(rs, "expense_date"),
                rs.getBigDecimal("amount"), rs.getString("description"));
        c.assignNumber(rs.getString("claim_number"));
        c.setStatus(RequestStatus.valueOf(rs.getString("status")));
        c.setSubmittedAt(dateTime(rs, "submitted_at"));
        c.setClosedAt(dateTime(rs, "closed_at"));
        c.setVersion(rs.getInt("version"));
        c.setApprovedAmount(rs.getBigDecimal("approved_amount"));
        c.setRemarks(rs.getString("remarks"));
        c.setDepartment(DepartmentDAO.ref(rs, "department_id"));
        Employee claimant = new Employee(rs.getString("claimant_id"), rs.getString("claimant_name"));
        claimant.setDepartment(c.getDepartment());
        claimant.setAccount(userRef(rs.getString("claimant_username")));
        c.setRequester(claimant);
        c.setApprover(userRef(rs.getString("approver")));
        if (rs.getString("voucher_number") != null) {
            c.setVoucher(new PettyCashTransaction(rs.getString("voucher_number"), TransactionType.DISBURSEMENT,
                    new HashMap<>()));
        }
        return c;
    }

    @Override
    protected StatusHistoryEntry newHistory(RequestStatus oldStatus, RequestStatus newStatus, UserAccount by) {
        return new ClaimStatusHistory(oldStatus, newStatus, by);
    }

    /** Same employee, date, amount and receipt file already claimed (and not rejected). */
    public boolean existsDuplicate(String employeeId, LocalDate date, BigDecimal amount, String receiptNo) {
        return exists("select 1 from reimbursement_claim c join request_attachment a on a.owner_number = c.claim_number "
                + "where c.claimant_id = ? and c.expense_date = ? and c.amount = ? and lower(a.file_name) = lower(?) "
                + "and c.status <> 'REJECTED' limit 1", employeeId, date, amount, receiptNo);
    }

    /** Claim, receipt and first status-history entry are stored in one transaction. */
    public void saveWithHistory(ReimbursementClaim c, ClaimStatusHistory h) {
        inTransaction(() -> {
            execute("insert into reimbursement_claim (claim_number, status, submitted_at, closed_at, version, "
                    + "expense_category, expense_date, amount, description, approved_amount, remarks, claimant_id, "
                    + "department_id) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    c.getNumber(), c.getStatus(), c.getSubmittedAt(), c.getClosedAt(), c.getVersion(),
                    c.getExpenseCategory(), c.getExpenseDate(), c.getAmount(), c.getDescription(), c.getApprovedAmount(),
                    c.getRemarks(), c.getRequester().getEmployeeId(),
                    c.getDepartment() == null ? null : c.getDepartment().getDepartmentId());
            saveAttachments(c);
            h.setItemNumber(c.getNumber());
            saveHistory(h);
        });
    }

    public List<ReimbursementClaim> findByEmployee(String employeeId) {
        return query(baseSelect() + " where t.claimant_id = ? order by t.submitted_at desc", this::mapRow, employeeId);
    }

    public ReimbursementClaim findOwnByClaimNumber(String claimNumber, String employeeId) {
        return withChildren(queryOne(baseSelect() + " where t.claim_number = ? and t.claimant_id = ?", this::mapRow,
                claimNumber, employeeId));
    }

    /** Admin Manager queue: pending claims, oldest submission first. */
    public List<ReimbursementClaim> findPendingForVerification() {
        return query(baseSelect() + " where t.status = 'PENDING' order by t.submitted_at", this::mapRow);
    }

    /** Finance Manager queue: claims forwarded by the Admin Manager and not yet paid. */
    public List<ReimbursementClaim> findFinanceQueue() {
        return query(baseSelect() + " where t.status = 'IN_REVIEW' order by t.submitted_at", this::mapRow);
    }

    public ReimbursementClaim findByClaimNumber(String claimNumber) {
        return withChildren(findById(claimNumber));
    }

    private ReimbursementClaim withChildren(ReimbursementClaim c) {
        if (c != null) {
            loadHistory(c);
            loadAttachments(c);
            c.getVerifications().clear();
            c.getVerifications().addAll(query("select * from claim_verification where claim_number = ? order by verified_at",
                    rs -> {
                        ClaimVerification v = new ClaimVerification(rs.getString("verification_stage"),
                                userRef(rs.getString("verifier")), rs.getString("decision"), rs.getString("remarks"));
                        v.setVerificationId(rs.getString("verification_id"));
                        v.setClaimNumber(rs.getString("claim_number"));
                        v.setVerifiedAt(dateTime(rs, "verified_at"));
                        return v;
                    }, c.getNumber()));
        }
        return c;
    }

    /** All claims the employee submitted in the given month (shown to Finance next to the policy limit). */
    public List<ReimbursementClaim> findMonthlyClaims(String employeeId, YearMonth month) {
        return query(baseSelect() + " where t.claimant_id = ? and t.expense_date between ? and ? order by t.expense_date",
                this::mapRow, employeeId, month.atDay(1), month.atEndOfMonth());
    }

    public void saveVerification(ClaimVerification v) {
        execute("insert into claim_verification (verification_id, claim_number, verification_stage, decision, remarks, "
                + "verified_at, verifier) values (?, ?, ?, ?, ?, ?, ?) on conflict (verification_id) do nothing",
                v.getVerificationId(), v.getClaimNumber(), v.getVerificationStage(), v.getDecision(), v.getRemarks(),
                v.getVerifiedAt(), username(v.getVerifier()));
    }

    /** Writes the claim's state together with any new verification and status-history records. */
    @Override
    public void update(ReimbursementClaim c) {
        inTransaction(() -> {
            execute("update reimbursement_claim set status = ?, closed_at = ?, approved_amount = ?, remarks = ?, "
                    + "approver = ?, voucher_number = ?, version = version + 1 where claim_number = ?",
                    c.getStatus(), c.getClosedAt(), c.getApprovedAmount(), c.getRemarks(), username(c.getApprover()),
                    c.getVoucherNumber(), c.getNumber());
            c.setVersion(c.getVersion() + 1);
            for (ClaimVerification v : c.getVerifications()) {
                v.setClaimNumber(c.getNumber());
                saveVerification(v);
            }
            saveUnsavedHistory(c);
        });
    }
}
