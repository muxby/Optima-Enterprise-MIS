package optima.report;

import optima.dao.ReportDAO;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;

public class PettyCashReimbursementReportBuilder extends ReportBuilder {
    public PettyCashReimbursementReportBuilder(ReportDAO reportDAO, ReportDefinition definition) {
        super(reportDAO, definition);
    }

    @Override
    protected ReportData aggregate(ReportCriteria criteria) {
        return reportDAO.aggregate("PETTY_CASH_REIMBURSEMENTS", criteria);
    }
}
