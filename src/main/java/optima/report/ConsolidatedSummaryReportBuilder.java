package optima.report;

import optima.dao.ReportDAO;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;

/** Merges the headline figures of the five operational reports into one summary. */
public class ConsolidatedSummaryReportBuilder extends ReportBuilder {
    private static final String[] SOURCES = {
        "WORKFORCE_ATTENDANCE", "REQUEST_RESOLUTION", "ASSET_INVENTORY", "ROOM_UTILISATION", "PETTY_CASH_REIMBURSEMENTS"
    };

    public ConsolidatedSummaryReportBuilder(ReportDAO reportDAO, ReportDefinition definition) {
        super(reportDAO, definition);
    }

    @Override
    protected ReportData aggregate(ReportCriteria criteria) {
        ReportData summary = new ReportData();
        for (String source : SOURCES) {
            ReportData part = reportDAO.aggregate(source, criteria);
            summary.getKeyFigures().putAll(part.getKeyFigures());
            if ("WORKFORCE_ATTENDANCE".equals(source)) {
                summary.setDepartmentBreakdown(part.getDepartmentBreakdown());
                summary.setBreakdownTitle(part.getBreakdownTitle());
            }
        }
        summary.getCharts().add("Key figures");
        summary.getCharts().add(summary.getBreakdownTitle());
        return summary;
    }
}
