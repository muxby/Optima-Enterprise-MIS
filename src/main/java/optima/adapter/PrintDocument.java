package optima.adapter;

import java.util.ArrayList;
import java.util.List;

/** A rendered, printable document: title, monospaced body text and a confidentiality footer. */
public class PrintDocument {
    public static final int LINE_WIDTH = 95;
    public static final int LINES_PER_PAGE = 60;

    private String title;
    private String body;
    private String footer = "Confidential";
    private int pageCount;

    public PrintDocument(String title, String body) {
        this.title = title;
        this.body = body == null ? "" : body;
        this.pageCount = Math.max(1, (int) Math.ceil(wrappedLines().size() / (double) LINES_PER_PAGE));
    }

    /** Body split into lines no longer than LINE_WIDTH. */
    public List<String> wrappedLines() {
        List<String> lines = new ArrayList<>();
        for (String raw : body.replace("\r", "").replace("\t", "    ").split("\n", -1)) {
            String line = raw;
            while (line.length() > LINE_WIDTH) {
                int cut = line.lastIndexOf(' ', LINE_WIDTH);
                cut = cut <= 0 ? LINE_WIDTH : cut;
                lines.add(line.substring(0, cut));
                line = line.substring(cut).stripLeading();
            }
            lines.add(line);
        }
        return lines;
    }

    public String getTitle() { return title; } public void setTitle(String v) { this.title = v; }
    public String getBody() { return body; } public void setBody(String v) { this.body = v; }
    public String getFooter() { return footer; } public void setFooter(String v) { this.footer = v; }
    public int getPageCount() { return pageCount; } public void setPageCount(int v) { this.pageCount = v; }
}
