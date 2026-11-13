package optima.report;

import optima.dao.ReportDAO;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;

public class RoomUtilisationReportBuilder extends ReportBuilder {
    public RoomUtilisationReportBuilder(ReportDAO reportDAO, ReportDefinition definition) {
        super(reportDAO, definition);
    }

    @Override
    protected ReportData aggregate(ReportCriteria criteria) {
        return reportDAO.aggregate("ROOM_UTILISATION", criteria);
    }
}
