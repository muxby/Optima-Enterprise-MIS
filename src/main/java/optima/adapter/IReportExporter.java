package optima.adapter;

import java.io.File;

import optima.model.OperationalReport;

/** GRASP Polymorphism: one exporter per output format. */
public interface IReportExporter {
    File export(OperationalReport report, String location);
}
