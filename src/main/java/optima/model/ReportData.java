package optima.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Aggregated figures of one report: key figures, change against the previous period and a breakdown. */
public class ReportData {
    private Map<String, Double> keyFigures = new LinkedHashMap<>();
    private Map<String, Double> previousPeriodChange = new LinkedHashMap<>();
    private Map<String, Double> departmentBreakdown = new LinkedHashMap<>();
    private List<String> charts = new ArrayList<>();
    private String breakdownTitle = "Department breakdown";

    public void figure(String name, Number value) {
        keyFigures.put(name, value == null ? 0d : value.doubleValue());
    }

    public Map<String, Double> getKeyFigures() { return keyFigures; } public void setKeyFigures(Map<String, Double> v) { this.keyFigures = v; }
    public Map<String, Double> getPreviousPeriodChange() { return previousPeriodChange; } public void setPreviousPeriodChange(Map<String, Double> v) { this.previousPeriodChange = v; }
    public Map<String, Double> getDepartmentBreakdown() { return departmentBreakdown; } public void setDepartmentBreakdown(Map<String, Double> v) { this.departmentBreakdown = v; }
    public List<String> getCharts() { return charts; } public void setCharts(List<String> v) { this.charts = v; }
    public String getBreakdownTitle() { return breakdownTitle; } public void setBreakdownTitle(String v) { this.breakdownTitle = v; }
}
