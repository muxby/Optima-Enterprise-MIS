package optima.service;

import java.time.LocalDate;

public class DateRange {
    private LocalDate start;
    private LocalDate end;

    public DateRange(LocalDate start, LocalDate end) {
        this.start = start;
        this.end = end;
    }

    public boolean isValid() {
        return start != null && end != null && !end.isBefore(start);
    }

    public LocalDate getStart() { return start; } public void setStart(LocalDate v) { this.start = v; }
    public LocalDate getEnd() { return end; } public void setEnd(LocalDate v) { this.end = v; }
}
