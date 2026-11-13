package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.model.Employee;
import optima.model.PettyCashFund;
import optima.model.PettyCashTransaction;
import optima.model.enums.TransactionType;

public class PettyCashDAO extends JdbcRepository<PettyCashTransaction, String> {
    public PettyCashDAO() {
        super("petty_cash_transaction", "voucher_number");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, d.department_name, d.department_code, e.full_name as payee_full_name "
                + "from petty_cash_transaction t left join department d on d.department_id = t.department_id "
                + "left join employee e on e.employee_id = t.payee_employee_id";
    }

    @Override
    protected PettyCashTransaction mapRow(ResultSet rs) throws SQLException {
        Map<String, Object> details = new HashMap<>();
        details.put("date", date(rs, "entry_date"));
        details.put("amount", rs.getBigDecimal("amount"));
        details.put("category", rs.getString("category"));
        details.put("department", DepartmentDAO.ref(rs, "department_id"));
        details.put("payee", rs.getString("payee_name"));
        if (rs.getString("payee_employee_id") != null) {
            details.put("payeeEmployee", new Employee(rs.getString("payee_employee_id"), rs.getString("payee_full_name")));
        }
        details.put("description", rs.getString("remarks"));
        details.put("billReference", rs.getString("bill_reference"));
        PettyCashTransaction t = new PettyCashTransaction(rs.getString("voucher_number"),
                TransactionType.valueOf(rs.getString("transaction_type")), details);
        t.setBalanceAfter(rs.getBigDecimal("balance_after"));
        t.setRecordedAt(dateTime(rs, "recorded_at"));
        t.setRecordedBy(userRef(rs.getString("recorded_by")));
        return t;
    }

    private PettyCashFund mapFund(ResultSet rs) throws SQLException {
        return new PettyCashFund(rs.getString("fund_id"), rs.getBigDecimal("current_balance"),
                rs.getBigDecimal("float_limit"), rs.getBigDecimal("single_transaction_limit"),
                rs.getBigDecimal("low_balance_threshold"));
    }

    public PettyCashFund loadFund() {
        return queryOne("select * from petty_cash_fund order by fund_id limit 1", this::mapFund);
    }

    /** SELECT ... FOR UPDATE: the balance cannot change under a transaction that is being confirmed. */
    public PettyCashFund lockFund() {
        return queryOne("select * from petty_cash_fund order by fund_id limit 1 for update", this::mapFund);
    }

    public List<PettyCashTransaction> findRecent(int limit) {
        return query(baseSelect() + " order by t.recorded_at desc limit ?", this::mapRow, limit);
    }

    /** True when a reversal entry already exists for the voucher. */
    public boolean existsReversalOf(String voucherNumber) {
        return exists("select 1 from petty_cash_transaction where transaction_type = 'REVERSAL' and bill_reference = ? "
                + "limit 1", voucherNumber);
    }

    public void saveTransaction(PettyCashTransaction t) {
        execute("insert into petty_cash_transaction (voucher_number, fund_id, transaction_type, amount, category, "
                + "bill_reference, entry_date, balance_after, remarks, recorded_at, recorded_by, department_id, "
                + "payee_employee_id, payee_name) values (?, (select fund_id from petty_cash_fund order by fund_id limit 1), "
                + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", t.getVoucherNumber(), t.getTransactionType(), t.getAmount(),
                t.getCategory(), t.getBillReference(), t.getEntryDate(), t.getBalanceAfter(), t.getRemarks(),
                t.getRecordedAt(), username(t.getRecordedBy()),
                t.getDepartmentCharged() == null ? null : t.getDepartmentCharged().getDepartmentId(),
                t.getPayee() == null ? null : t.getPayee().getEmployeeId(), t.getPayeeName());
    }

    public void updateFund(PettyCashFund f) {
        execute("update petty_cash_fund set current_balance = ? where fund_id = ?", f.getCurrentBalance(), f.getFundId());
    }
}
