package optima.adapter;

import java.io.File;

import optima.model.OperationalReport;

public class PdfReportExporter implements IReportExporter {
    @Override
    public File export(OperationalReport report, String location) {
        try {
            File file = PdfDocumentWriter.write(report.toPrintDocument(), new File(location));
            report.setOutputFormat("PDF");
            report.setFileLocation(file.getAbsolutePath());
            return file;
        } catch (Exception e) {
            throw new IllegalStateException("Could not export the report as PDF: " + e.getMessage(), e);
        }
    }
}
