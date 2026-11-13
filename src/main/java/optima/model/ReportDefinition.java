package optima.model;

import optima.model.enums.ReportType;

public class ReportDefinition {
    private String definitionId;
    private String reportName;
    private ReportType reportType;
    private String description;
    private String dataSources;
    private boolean isActive = true;

    public ReportDefinition(String definitionId, String reportName, ReportType reportType) {
        this.definitionId = definitionId;
        this.reportName = reportName;
        this.reportType = reportType;
    }

    @Override
    public String toString() {
        return reportName;
    }

    public String getDefinitionId() { return definitionId; } public void setDefinitionId(String v) { this.definitionId = v; }
    public String getReportName() { return reportName; } public void setReportName(String v) { this.reportName = v; }
    public ReportType getReportType() { return reportType; } public void setReportType(ReportType v) { this.reportType = v; }
    public String getDescription() { return description; } public void setDescription(String v) { this.description = v; }
    public String getDataSources() { return dataSources; } public void setDataSources(String v) { this.dataSources = v; }
    public boolean isActive() { return isActive; } public void setActive(boolean v) { this.isActive = v; }
}
