package optima.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

import optima.adapter.PrintDocument;
import optima.adapter.Printable;
import optima.model.enums.TransactionType;

public class PettyCashTransaction extends LedgerEntry implements Printable {
    private String voucherNumber;
    private TransactionType transactionType;
    private BigDecimal amount;
    private String category;
    private String billReference;
    private Department departmentCharged;
    private Employee payee;
    private String payeeName;

    /** details keys: date, amount, category, department, payee, payeeEmployee, description, billReference. */
    public PettyCashTransaction(String voucherNo, TransactionType type, Map<String, Object> details) {
        this.voucherNumber = voucherNo;
        this.entryId = voucherNo;
        this.transactionType = type;
        this.entryDate = (LocalDate) details.get("date");
        this.amount = (BigDecimal) details.get("amount");
        this.category = (String) details.get("category");
        this.departmentCharged = (Department) details.get("department");
        this.payeeName = (String) details.get("payee");
        this.payee = (Employee) details.get("payeeEmployee");
        this.remarks = (String) details.get("description");
        this.billReference = (String) details.get("billReference");
    }

    @Override
    public PrintDocument toPrintDocument() {
        StringBuilder b = new StringBuilder();
        b.append("PETTY CASH VOUCHER\n\n");
        b.append("Voucher No     : ").append(voucherNumber).append('\n');
        b.append("Type           : ").append(transactionType).append('\n');
        b.append("Date           : ").append(entryDate).append('\n');
        b.append("Amount (PKR)   : ").append(String.format("%,.2f", amount)).append('\n');
        b.append("Category       : ").append(category == null ? "-" : category).append('\n');
        b.append("Department     : ").append(departmentCharged == null ? "-" : departmentCharged.getDepartmentName()).append('\n');
        b.append("Payee          : ").append(payeeName == null ? "-" : payeeName).append('\n');
        b.append("Bill reference : ").append(billReference == null ? "-" : billReference).append('\n');
        b.append("Description    : ").append(remarks == null ? "-" : remarks).append('\n');
        b.append("Balance after  : ").append(String.format("%,.2f", balanceAfter)).append('\n');
        b.append("Recorded by    : ").append(recordedBy == null ? "-" : recordedBy.getUsername()).append("\n\n\n");
        b.append("Payee signature: ______________________     Authorised by: ______________________\n");
        return new PrintDocument("Petty Cash Voucher " + voucherNumber, b.toString());
    }

    @Override
    public String describe() {
        return transactionType + " " + String.format("%,.2f", amount) + (category == null ? "" : " - " + category);
    }

    public String getVoucherNumber() { return voucherNumber; } public void setVoucherNumber(String v) { this.voucherNumber = v; }
    public TransactionType getTransactionType() { return transactionType; } public void setTransactionType(TransactionType v) { this.transactionType = v; }
    public BigDecimal getAmount() { return amount; } public void setAmount(BigDecimal v) { this.amount = v; }
    public String getCategory() { return category; } public void setCategory(String v) { this.category = v; }
    public String getBillReference() { return billReference; } public void setBillReference(String v) { this.billReference = v; }
    public Department getDepartmentCharged() { return departmentCharged; } public void setDepartmentCharged(Department v) { this.departmentCharged = v; }
    public Employee getPayee() { return payee; } public void setPayee(Employee v) { this.payee = v; }
    public String getPayeeName() { return payeeName; } public void setPayeeName(String v) { this.payeeName = v; }
}
