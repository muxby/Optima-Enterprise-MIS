package optima.adapter;

import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.PrinterJob;
import java.io.File;
import java.util.List;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;

import optima.dao.DatabaseConnection;

/**
 * GRASP Protected Variations: wraps the Java Print Service API.
 * The printer comes from config.properties (print.printer). When it is blank or the printer
 * cannot be reached, print() returns false and callers fall back to saveAsPdf() ("printer offline").
 */
public class JavaPrintServiceAdapter implements IPrintService {
    private final String defaultPrinter;

    public JavaPrintServiceAdapter() {
        this.defaultPrinter = DatabaseConnection.getInstance().getProperty("print.printer", "").trim();
    }

    @Override
    public boolean print(PrintDocument doc) {
        if (defaultPrinter.isEmpty()) {
            return false;
        }
        try {
            PrintService service = findService();
            if (service == null) {
                return false;
            }
            List<String> lines = doc.wrappedLines();
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setPrintService(service);
            job.setJobName(doc.getTitle());
            job.setPrintable((graphics, format, pageIndex) -> {
                if (pageIndex >= doc.getPageCount()) {
                    return java.awt.print.Printable.NO_SUCH_PAGE;
                }
                drawPage((Graphics2D) graphics, format, doc, lines, pageIndex);
                return java.awt.print.Printable.PAGE_EXISTS;
            });
            job.print();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private PrintService findService() {
        if ("default".equalsIgnoreCase(defaultPrinter)) {
            return PrintServiceLookup.lookupDefaultPrintService();
        }
        for (PrintService s : PrintServiceLookup.lookupPrintServices(null, null)) {
            if (s.getName().equalsIgnoreCase(defaultPrinter)) {
                return s;
            }
        }
        return null;
    }

    private void drawPage(Graphics2D g, PageFormat format, PrintDocument doc, List<String> lines, int pageIndex) {
        g.translate(format.getImageableX(), format.getImageableY());
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        g.drawString(doc.getTitle(), 0, 16);
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 8));
        int y = 40;
        int from = pageIndex * PrintDocument.LINES_PER_PAGE;
        for (int i = from; i < Math.min(lines.size(), from + PrintDocument.LINES_PER_PAGE); i++) {
            g.drawString(lines.get(i), 0, y);
            y += 11;
        }
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 8));
        g.drawString(doc.getFooter() + "   -   Page " + (pageIndex + 1) + " of " + doc.getPageCount(), 0,
                (int) format.getImageableHeight() - 4);
    }


    /** UC11 SD operation: sends a formatted petty cash voucher to the print service. */
    public boolean sendVoucherToPrintService(PrintDocument voucherDetails) {
        return print(voucherDetails);
    }

    /** UC14 SD operation: sends a rendered operational report to the print service. */
    public boolean sendReportToPrintService(PrintDocument renderedReport) {
        return print(renderedReport);
    }

    @Override
    public File saveAsPdf(PrintDocument doc, String path) {
        try {
            return PdfDocumentWriter.write(doc, new File(path));
        } catch (Exception e) {
            throw new IllegalStateException("Could not save the PDF to " + path + ": " + e.getMessage(), e);
        }
    }
}
