package optima.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Abstract transaction of a ledger (petty cash book or stock ledger). */
public abstract class LedgerEntry {
    protected String entryId;
    protected LocalDate entryDate;
    protected BigDecimal balanceAfter;
    protected String remarks;
    protected LocalDateTime recordedAt = LocalDateTime.now();
    protected UserAccount recordedBy;

    public abstract String describe();

    public String getEntryId() { return entryId; } public void setEntryId(String v) { this.entryId = v; }
    public LocalDate getEntryDate() { return entryDate; } public void setEntryDate(LocalDate v) { this.entryDate = v; }
    public BigDecimal getBalanceAfter() { return balanceAfter; } public void setBalanceAfter(BigDecimal v) { this.balanceAfter = v; }
    public String getRemarks() { return remarks; } public void setRemarks(String v) { this.remarks = v; }
    public LocalDateTime getRecordedAt() { return recordedAt; } public void setRecordedAt(LocalDateTime v) { this.recordedAt = v; }
    public UserAccount getRecordedBy() { return recordedBy; } public void setRecordedBy(UserAccount v) { this.recordedBy = v; }
}
