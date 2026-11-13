package optima.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import optima.model.enums.TransactionType;

/** GRASP Information Expert + Creator: knows balance and limits and creates its transactions. */
public class PettyCashFund {
    private String fundId;
    private BigDecimal currentBalance;
    private BigDecimal floatLimit;
    private BigDecimal singleTransactionLimit;
    private BigDecimal lowBalanceThreshold;
    private final List<PettyCashTransaction> transactions = new ArrayList<>();

    public PettyCashFund(String fundId, BigDecimal currentBalance, BigDecimal floatLimit,
                         BigDecimal singleTransactionLimit, BigDecimal lowBalanceThreshold) {
        this.fundId = fundId;
        this.currentBalance = currentBalance;
        this.floatLimit = floatLimit;
        this.singleTransactionLimit = singleTransactionLimit;
        this.lowBalanceThreshold = lowBalanceThreshold;
    }

    public boolean canDisburse(BigDecimal amount) {
        return amount != null && amount.signum() > 0 && amount.compareTo(singleTransactionLimit) <= 0
                && amount.compareTo(currentBalance) <= 0;
    }

    public BigDecimal previewBalance(BigDecimal amount) {
        return currentBalance.subtract(amount);
    }

    public PettyCashTransaction recordDisbursement(String voucherNo, Map<String, Object> details, UserAccount user) {
        BigDecimal amount = (BigDecimal) details.get("amount");
        if (!canDisburse(amount)) {
            throw new IllegalStateException("Disbursement exceeds the available balance or the single-transaction limit.");
        }
        PettyCashTransaction txn = new PettyCashTransaction(voucherNo, TransactionType.DISBURSEMENT, details);
        debit(amount);
        txn.setBalanceAfter(currentBalance);
        txn.setRecordedBy(user);
        transactions.add(txn);
        return txn;
    }

    /** Tops the fund up; the balance may never exceed the float limit. */
    public boolean canReplenish(BigDecimal amount) {
        return amount != null && amount.signum() > 0 && currentBalance.add(amount).compareTo(floatLimit) <= 0;
    }

    public PettyCashTransaction recordReplenishment(String voucherNo, Map<String, Object> details, UserAccount user) {
        BigDecimal amount = (BigDecimal) details.get("amount");
        if (!canReplenish(amount)) {
            throw new IllegalStateException("Replenishment would exceed the float limit of " + floatLimit.toPlainString() + ".");
        }
        PettyCashTransaction txn = new PettyCashTransaction(voucherNo, TransactionType.REPLENISHMENT, details);
        currentBalance = currentBalance.add(amount);
        txn.setBalanceAfter(currentBalance);
        txn.setRecordedBy(user);
        transactions.add(txn);
        return txn;
    }

    /**
     * Cancels an earlier transaction with an opposite entry: a reversed disbursement returns the
     * money to the fund, a reversed replenishment takes it out again.
     */
    public PettyCashTransaction recordReversal(String voucherNo, PettyCashTransaction original, String reason,
                                               UserAccount user) {
        boolean wasDisbursement = original.getTransactionType() == TransactionType.DISBURSEMENT;
        BigDecimal amount = original.getAmount();
        if (original.getTransactionType() == TransactionType.REVERSAL) {
            throw new IllegalStateException("A reversal cannot be reversed.");
        }
        if (!wasDisbursement && amount.compareTo(currentBalance) > 0) {
            throw new IllegalStateException("The balance is too low to reverse this replenishment.");
        }
        Map<String, Object> details = new java.util.HashMap<>();
        details.put("date", java.time.LocalDate.now());
        details.put("amount", amount);
        details.put("category", "Reversal");
        details.put("department", original.getDepartmentCharged());
        details.put("payee", original.getPayeeName());
        details.put("description", reason);
        details.put("billReference", original.getVoucherNumber());
        PettyCashTransaction txn = new PettyCashTransaction(voucherNo, TransactionType.REVERSAL, details);
        currentBalance = wasDisbursement ? currentBalance.add(amount) : currentBalance.subtract(amount);
        txn.setBalanceAfter(currentBalance);
        txn.setRecordedBy(user);
        transactions.add(txn);
        return txn;
    }

    private void debit(BigDecimal amount) {
        currentBalance = currentBalance.subtract(amount);
    }

    public boolean isBelowThreshold() {
        return currentBalance.compareTo(lowBalanceThreshold) < 0;
    }

    public String getFundId() { return fundId; } public void setFundId(String v) { this.fundId = v; }
    public BigDecimal getCurrentBalance() { return currentBalance; } public void setCurrentBalance(BigDecimal v) { this.currentBalance = v; }
    public BigDecimal getFloatLimit() { return floatLimit; } public void setFloatLimit(BigDecimal v) { this.floatLimit = v; }
    public BigDecimal getSingleTransactionLimit() { return singleTransactionLimit; } public void setSingleTransactionLimit(BigDecimal v) { this.singleTransactionLimit = v; }
    public BigDecimal getLowBalanceThreshold() { return lowBalanceThreshold; } public void setLowBalanceThreshold(BigDecimal v) { this.lowBalanceThreshold = v; }
    public List<PettyCashTransaction> getTransactions() { return transactions; }
}
