package optima.report;

import java.util.Map;

import optima.dao.ReportDAO;
import optima.model.OperationalReport;
import optima.model.ReportCriteria;
import optima.model.ReportData;
import optima.model.ReportDefinition;

/**
 * GRASP Polymorphism + Creator (Template Method): build() is fixed; each subclass overrides
 * aggregate(). The builder has all initialising data of the OperationalReport, so it creates it.
 */
public abstract class ReportBuilder {
    protected ReportDAO reportDAO;
    protected ReportDefinition definition;
    private ReportCriteria criteria;

    protected ReportBuilder(ReportDAO reportDAO, ReportDefinition definition) {
        this.reportDAO = reportDAO;
        this.definition = definition;
    }

    public OperationalReport build(ReportCriteria criteria) {
        this.criteria = criteria;
        ReportData data = aggregate(criteria);
        compareWithPrevious(data);
        return new OperationalReport(definition, criteria, data);
    }

    protected abstract ReportData aggregate(ReportCriteria criteria);

    /** Percentage change of every key figure against the preceding period of equal length. */
    protected void compareWithPrevious(ReportData data) {
        ReportData previous = aggregate(criteria.previousPeriod());
        for (Map.Entry<String, Double> e : data.getKeyFigures().entrySet()) {
            Double before = previous.getKeyFigures().get(e.getKey());
            if (before != null && before != 0d) {
                data.getPreviousPeriodChange().put(e.getKey(), (e.getValue() - before) / Math.abs(before) * 100d);
            }
        }
    }
}
