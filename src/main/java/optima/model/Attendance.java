package optima.model;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** GRASP Information Expert: computes its own hours and status. */
public class Attendance {
    private long attendanceId;
    private LocalDate attendanceDate;
    private LocalTime checkIn;
    private LocalTime checkOut;
    private String attendanceStatus;
    private double hoursWorked;
    private int lateMinutes;
    private String sourcePunchReference;
    private final List<AttendanceException> exceptions = new ArrayList<>();

    public Attendance(LocalDate attendanceDate, LocalTime checkIn, LocalTime checkOut) {
        this.attendanceDate = attendanceDate;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
    }

    public double calculateHours() {
        hoursWorked = (checkIn == null || checkOut == null) ? 0
                : Math.round(Duration.between(checkIn, checkOut).toMinutes() / 60.0 * 100) / 100.0;
        return hoursWorked;
    }

    public void markStatus(LocalTime lateThreshold) {
        if (checkIn == null) {
            attendanceStatus = "Absent";
            lateMinutes = 0;
        } else if (checkIn.isAfter(lateThreshold)) {
            attendanceStatus = "Late";
            lateMinutes = (int) Duration.between(lateThreshold, checkIn).toMinutes();
        } else {
            attendanceStatus = "Present";
            lateMinutes = 0;
        }
    }

    public long getAttendanceId() { return attendanceId; } public void setAttendanceId(long v) { this.attendanceId = v; }
    public LocalDate getAttendanceDate() { return attendanceDate; } public void setAttendanceDate(LocalDate v) { this.attendanceDate = v; }
    public LocalTime getCheckIn() { return checkIn; } public void setCheckIn(LocalTime v) { this.checkIn = v; }
    public LocalTime getCheckOut() { return checkOut; } public void setCheckOut(LocalTime v) { this.checkOut = v; }
    public String getAttendanceStatus() { return attendanceStatus; } public void setAttendanceStatus(String v) { this.attendanceStatus = v; }
    public double getHoursWorked() { return hoursWorked; } public void setHoursWorked(double v) { this.hoursWorked = v; }
    public int getLateMinutes() { return lateMinutes; } public void setLateMinutes(int v) { this.lateMinutes = v; }
    public String getSourcePunchReference() { return sourcePunchReference; } public void setSourcePunchReference(String v) { this.sourcePunchReference = v; }
    public List<AttendanceException> getExceptions() { return exceptions; }
}
