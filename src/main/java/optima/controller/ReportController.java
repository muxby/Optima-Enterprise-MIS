package optima.controller;

import java.io.File;
import java.util.List;
import java.util.Map;

import optima.adapter.IPrintService;
import optima.adapter.IReportExporter;
import optima.adapter.JavaPrintServiceAdapter;
import optima.adapter.PrintDocument;
import optima.dao.DepartmentDAO;
import optima.dao.ReportDAO;
import optima.model.Department;
import optima.model.OperationalReport;
import optima.model.ReportCriteria;
import optima.model.ReportDefinition;
import optima.model.UserAccount;
import optima.model.enums.OutputOption;
import optima.model.enums.ReportType;
import optima.report.ReportBuilder;
import optima.service.DateRange;
import optima.service.OperationResult;
import optima.service.ReportBuilderFactory;

/** GRASP Controller for UC-14 Generate Operational Report (read-only). */
public class ReportController extends UseCaseController {
    private final ReportDAO reportDAO = new ReportDAO();
    private final ReportBuilderFactory factory = new ReportBuilderFactory(reportDAO);
    private final IPrintService printer = new JavaPrintServiceAdapter();
    private OperationalReport report;
    private ReportCriteria criteria;

    public ReportController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<ReportDefinition> openReportsModule() {
        requirePermission(Modules.REPORTS, Modules.VIEW);
        return reportDAO.findActiveDefinitions();
    }

    public List<Department> getDepartments() {
        return new DepartmentDAO().findAllActive();
    }

    public OperationalReport selectReportAndFilters(ReportType reportType, DateRange reportingPeriod,
                                                    List<Department> departments) {
        requirePermission(Modules.REPORTS, Modules.CREATE);
        report = null;
        criteria = new ReportCriteria(reportType, reportingPeriod, departments);
        boolean ok = criteria.validate();
        if (!ok) {
            throw new IllegalArgumentException("Select a report and a valid period (the start may not be after the end "
                    + "or in the future).");
        }
        ReportBuilder builder = factory.getBuilder(reportType);
        report = builder.build(criteria);
        report.setGeneratedBy(currentUser);
        return report;
    }

    public List<Object> reviewReportAndOptionallyDrillDown(String figure) {
        requirePermission(Modules.REPORTS, Modules.VIEW);
        if (report == null) {
            return List.of();
        }
        return reportDAO.findUnderlying(figure, criteria);
    }

    public OperationResult choosePrintOrExport(OutputOption option) {
        requirePermission(Modules.REPORTS, Modules.CREATE);
        if (report == null) {
            return OperationResult.fail("Generate a report first.");
        }
        PrintDocument doc = report.toPrintDocument();
        if (option == OutputOption.PRINT) {
            boolean printed = printer.print(doc);
            if (!printed) {
                return OperationResult.fail("The print service is not available (no printer is configured or it is "
                        + "offline). Export the report as PDF instead.");
            }
            report.setOutputFormat("PRINT");
            reportDAO.save(report);
            audit.record(currentUser, "REPORT_PRINT", "OperationalReport", report.getReportId(),
                    report.getDefinition().getReportName());
            return OperationResult.ok(report.getReportId(), Map.of("pages", doc.getPageCount()));
        }
        // EXPORT continues with saveReportAsPDFOrCSV(format, location)
        return OperationResult.ok(report.getReportId(), Map.of("pages", doc.getPageCount(), "document", doc));
    }

    public OperationResult saveReportAsPDFOrCSV(String format, String location) {
        requirePermission(Modules.REPORTS, Modules.CREATE);
        if (report == null) {
            return OperationResult.fail("Generate a report first.");
        }
        if (blank(location)) {
            return OperationResult.fail("Choose where to save the report.");
        }
        IReportExporter exporter = factory.getExporter(format);
        File file = exporter.export(report, location);
        reportDAO.save(report);
        audit.record(currentUser, "REPORT_EXPORT", "OperationalReport", report.getReportId(),
                report.getDefinition().getReportName() + " -> " + file.getName());
        return OperationResult.ok(report.getReportId(), Map.of("file", file.getAbsolutePath()));
    }

    public OperationalReport getReport() {
        return report;
    }
}
