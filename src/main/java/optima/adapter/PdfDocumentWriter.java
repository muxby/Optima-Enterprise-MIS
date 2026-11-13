package optima.adapter;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;

/** Renders a PrintDocument to a paginated A4 PDF (title, body, "Confidential - Page x of y" footer). */
final class PdfDocumentWriter {
    private static final float MARGIN = 50f;
    private static final float FONT_SIZE = 8.5f;
    private static final float LEADING = 11.5f;

    private PdfDocumentWriter() {
    }

    static File write(PrintDocument doc, File target) throws IOException {
        File parent = target.getAbsoluteFile().getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        List<String> lines = doc.wrappedLines();
        int pages = doc.getPageCount();
        try (PDDocument pdf = new PDDocument()) {
            for (int p = 0; p < pages; p++) {
                PDPage page = new PDPage(PDRectangle.A4);
                pdf.addPage(page);
                float top = page.getMediaBox().getHeight() - MARGIN;
                try (PDPageContentStream out = new PDPageContentStream(pdf, page)) {
                    out.beginText();
                    out.setFont(PDType1Font.HELVETICA_BOLD, 14);
                    out.newLineAtOffset(MARGIN, top);
                    out.showText(clean(doc.getTitle()));
                    out.endText();

                    out.beginText();
                    out.setFont(PDType1Font.COURIER, FONT_SIZE);
                    out.setLeading(LEADING);
                    out.newLineAtOffset(MARGIN, top - 28);
                    int from = p * PrintDocument.LINES_PER_PAGE;
                    int to = Math.min(lines.size(), from + PrintDocument.LINES_PER_PAGE);
                    for (int i = from; i < to; i++) {
                        out.showText(clean(lines.get(i)));
                        out.newLine();
                    }
                    out.endText();

                    out.beginText();
                    out.setFont(PDType1Font.HELVETICA, 8);
                    out.newLineAtOffset(MARGIN, 30);
                    out.showText(clean(doc.getFooter()) + "   -   Page " + (p + 1) + " of " + pages);
                    out.endText();
                }
            }
            pdf.save(target);
        }
        return target;
    }

    /** The standard PDF fonts only cover Latin-1; anything else is replaced. */
    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            b.append(c >= 32 && c <= 126 || c >= 161 && c <= 255 ? c : (c == '–' || c == '—' ? '-' : '?'));
        }
        return b.toString();
    }
}
