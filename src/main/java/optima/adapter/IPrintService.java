package optima.adapter;

import java.io.File;

/** GRASP Indirection: isolates Optima from the Print Service actor. */
public interface IPrintService {
    boolean print(PrintDocument doc);

    File saveAsPdf(PrintDocument doc, String path);
}
