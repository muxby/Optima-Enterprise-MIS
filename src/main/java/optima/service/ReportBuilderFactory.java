package optima.service;

import optima.adapter.CsvReportExporter;
import optima.adapter.IReportExporter;
import optima.adapter.PdfReportExporter;
import optima.dao.ReportDAO;
import optima.model.ReportDefinition;
import optima.model.enums.ReportType;
import optima.report.AssetInventoryReportBuilder;
import optima.report.ConsolidatedSummaryReportBuilder;
import optima.report.PettyCashReimbursementReportBuilder;
import optima.report.ReportBuilder;
import optima.report.RequestResolutionReportBuilder;
import optima.report.RoomUtilisationReportBuilder;
import optima.report.WorkforceAttendanceReportBuilder;

/** GRASP Pure Fabrication + Creator: picks the concrete builder and exporter. */
public class ReportBuilderFactory {
    private final ReportDAO reportDAO;

    public ReportBuilderFactory(ReportDAO reportDAO) {
        this.reportDAO = reportDAO;
    }

    public ReportBuilder getBuilder(ReportType type) {
        ReportDefinition definition = reportDAO.findDefinition(type);
        if (definition == null) {
            throw new IllegalArgumentException("No active report definition for " + type);
        }
        switch (type) {
            case WORKFORCE_ATTENDANCE:
                return new WorkforceAttendanceReportBuilder(reportDAO, definition);
            case REQUEST_RESOLUTION:
                return new RequestResolutionReportBuilder(reportDAO, definition);
            case ASSET_INVENTORY:
                return new AssetInventoryReportBuilder(reportDAO, definition);
            case ROOM_UTILISATION:
                return new RoomUtilisationReportBuilder(reportDAO, definition);
            case PETTY_CASH_REIMBURSEMENTS:
                return new PettyCashReimbursementReportBuilder(reportDAO, definition);
            default:
                return new ConsolidatedSummaryReportBuilder(reportDAO, definition);
        }
    }

    public IReportExporter getExporter(String format) {
        return "CSV".equalsIgnoreCase(format) ? new CsvReportExporter() : new PdfReportExporter();
    }
}
