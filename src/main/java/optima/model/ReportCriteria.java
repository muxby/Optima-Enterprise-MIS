package optima.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import optima.model.enums.ReportType;
import optima.service.DateRange;

public class ReportCriteria {
    private ReportType reportType;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private List<Department> departments = new ArrayList<>();

    public ReportCriteria(ReportType reportType, DateRange reportingPeriod, List<Department> departments) {
        this.reportType = reportType;
        if (reportingPeriod != null) {
            this.periodStart = reportingPeriod.getStart();
            this.periodEnd = reportingPeriod.getEnd();
        }
        if (departments != null) {
            this.departments = departments;
        }
    }

    public boolean validate() {
        return reportType != null && periodStart != null && periodEnd != null && !periodEnd.isBefore(periodStart)
                && !periodStart.isAfter(LocalDate.now());
    }

    /** The period of equal length that ends the day before this one starts. */
    public ReportCriteria previousPeriod() {
        long days = java.time.temporal.ChronoUnit.DAYS.between(periodStart, periodEnd) + 1;
        return new ReportCriteria(reportType, new DateRange(periodStart.minusDays(days), periodStart.minusDays(1)), departments);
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

    public ReportType getReportType() { return reportType; } public void setReportType(ReportType v) { this.reportType = v; }
    public LocalDate getPeriodStart() { return periodStart; } public void setPeriodStart(LocalDate v) { this.periodStart = v; }
    public LocalDate getPeriodEnd() { return periodEnd; } public void setPeriodEnd(LocalDate v) { this.periodEnd = v; }
    public List<Department> getDepartments() { return departments; } public void setDepartments(List<Department> v) { this.departments = v; }
}
