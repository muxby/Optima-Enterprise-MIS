package optima.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import optima.adapter.PrintDocument;
import optima.adapter.Printable;

public class OperationalReport implements Printable {
    private String reportId;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDateTime generatedAt = LocalDateTime.now();
    private String outputFormat;
    private String fileLocation;

    private ReportDefinition definition;
    private ReportData data;
    private UserAccount generatedBy;
    private List<Department> departments = new ArrayList<>();

    public OperationalReport(ReportDefinition definition, ReportCriteria criteria, ReportData data) {
        this.reportId = "RPT-" + DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(generatedAt);
        this.definition = definition;
        this.data = data;
        if (criteria != null) {
            this.periodStart = criteria.getPeriodStart();
            this.periodEnd = criteria.getPeriodEnd();
            this.departments = criteria.getDepartments();
        }
    }

    public String describeFilters() {
        if (departments.isEmpty()) {
            return "All departments";
        }
        StringBuilder b = new StringBuilder();
        for (Department d : departments) {
            b.append(b.length() == 0 ? "" : ", ").append(d.getDepartmentName());
        }
        return b.toString();
    }

    public static String formatNumber(double v) {
        return v == Math.rint(v) ? String.format("%,.0f", v) : String.format("%,.2f", v);
    }

    public static String formatChange(Double pct) {
        return pct == null ? "n/a" : String.format("%+.1f%%", pct);
    }

    @Override
    public PrintDocument toPrintDocument() {
        StringBuilder b = new StringBuilder();
        b.append("Period     : ").append(periodStart).append(" to ").append(periodEnd).append('\n');
        b.append("Filters    : ").append(describeFilters()).append('\n');
        b.append("Generated  : ").append(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(generatedAt));
        b.append(generatedBy == null ? "" : " by " + generatedBy.getUsername()).append("\n\n");
        b.append("KEY FIGURES\n");
        b.append(String.format("%-44s %16s %12s%n", "Figure", "Value", "vs previous"));
        b.append("-".repeat(74)).append('\n');
        for (Map.Entry<String, Double> e : data.getKeyFigures().entrySet()) {
            b.append(String.format("%-44s %16s %12s%n", e.getKey(), formatNumber(e.getValue()),
                    formatChange(data.getPreviousPeriodChange().get(e.getKey()))));
        }
        b.append('\n').append(data.getBreakdownTitle().toUpperCase()).append('\n');
        b.append("-".repeat(74)).append('\n');
        if (data.getDepartmentBreakdown().isEmpty()) {
            b.append("No data for the selected period.\n");
        }
        for (Map.Entry<String, Double> e : data.getDepartmentBreakdown().entrySet()) {
            b.append(String.format("%-44s %16s%n", e.getKey(), formatNumber(e.getValue())));
        }
        return new PrintDocument(definition.getReportName(), b.toString());
    }

    public String getReportId() { return reportId; } public void setReportId(String v) { this.reportId = v; }
    public LocalDate getPeriodStart() { return periodStart; } public void setPeriodStart(LocalDate v) { this.periodStart = v; }
    public LocalDate getPeriodEnd() { return periodEnd; } public void setPeriodEnd(LocalDate v) { this.periodEnd = v; }
    public LocalDateTime getGeneratedAt() { return generatedAt; } public void setGeneratedAt(LocalDateTime v) { this.generatedAt = v; }
    public String getOutputFormat() { return outputFormat; } public void setOutputFormat(String v) { this.outputFormat = v; }
    public String getFileLocation() { return fileLocation; } public void setFileLocation(String v) { this.fileLocation = v; }
    public ReportDefinition getDefinition() { return definition; } public void setDefinition(ReportDefinition v) { this.definition = v; }
    public ReportData getData() { return data; } public void setData(ReportData v) { this.data = v; }
    public UserAccount getGeneratedBy() { return generatedBy; } public void setGeneratedBy(UserAccount v) { this.generatedBy = v; }
    public List<Department> getDepartments() { return departments; } public void setDepartments(List<Department> v) { this.departments = v; }
}
