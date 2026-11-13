package optima.adapter;

import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import optima.model.OperationalReport;
import optima.model.ReportData;

public class CsvReportExporter implements IReportExporter {
    @Override
    public File export(OperationalReport report, String location) {
        File file = new File(location);
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        ReportData data = report.getData();
        try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8)) {
            out.println(csv("Report", report.getDefinition().getReportName()));
            out.println(csv("Period", report.getPeriodStart() + " to " + report.getPeriodEnd()));
            out.println(csv("Filters", report.describeFilters()));
            out.println(csv("Generated", String.valueOf(report.getGeneratedAt())));
            out.println(csv("Classification", "Confidential"));
            out.println();
            out.println(csv("Figure", "Value", "Change vs previous period (%)"));
            for (Map.Entry<String, Double> e : data.getKeyFigures().entrySet()) {
                Double change = data.getPreviousPeriodChange().get(e.getKey());
                out.println(csv(e.getKey(), String.valueOf(e.getValue()), change == null ? "" : String.format("%.1f", change)));
            }
            out.println();
            out.println(csv(data.getBreakdownTitle(), "Value"));
            for (Map.Entry<String, Double> e : data.getDepartmentBreakdown().entrySet()) {
                out.println(csv(e.getKey(), String.valueOf(e.getValue())));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Could not export the report as CSV: " + e.getMessage(), e);
        }
        report.setOutputFormat("CSV");
        report.setFileLocation(file.getAbsolutePath());
        return file;
    }

    private static String csv(String... cells) {
        StringBuilder b = new StringBuilder();
        for (String cell : cells) {
            String c = cell == null ? "" : cell;
            // quote, and neutralise leading formula characters so spreadsheets treat cells as text
            if (!c.isEmpty() && "=+-@".indexOf(c.charAt(0)) >= 0 && !c.matches("[-+]?[0-9.,]+")) {
                c = "'" + c;
            }
            b.append(b.length() == 0 ? "" : ",").append('"').append(c.replace("\"", "\"\"")).append('"');
        }
        return b.toString();
    }
}
