package optima.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public class RoomBooking {
    private String bookingId;
    private LocalDate bookingDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String title;
    private int attendeeCount;
    private String notes;
    private String bookingStatus = "CONFIRMED";
    private LocalDateTime createdAt = LocalDateTime.now();
    private Room room;
    private Employee organiser;

    public RoomBooking(String bookingId, Employee organiser, LocalDate date, LocalTime startTime, LocalTime endTime) {
        this.bookingId = bookingId;
        this.organiser = organiser;
        this.bookingDate = date;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public boolean overlaps(LocalTime start, LocalTime end) {
        return !"CANCELLED".equals(bookingStatus) && startTime.isBefore(end) && endTime.isAfter(start);
    }

    public void cancel() {
        this.bookingStatus = "CANCELLED";
    }

    public String getBookingId() { return bookingId; } public void setBookingId(String v) { this.bookingId = v; }
    public LocalDate getBookingDate() { return bookingDate; } public void setBookingDate(LocalDate v) { this.bookingDate = v; }
    public LocalTime getStartTime() { return startTime; } public void setStartTime(LocalTime v) { this.startTime = v; }
    public LocalTime getEndTime() { return endTime; } public void setEndTime(LocalTime v) { this.endTime = v; }
    public String getTitle() { return title; } public void setTitle(String v) { this.title = v; }
    public int getAttendeeCount() { return attendeeCount; } public void setAttendeeCount(int v) { this.attendeeCount = v; }
    public String getNotes() { return notes; } public void setNotes(String v) { this.notes = v; }
    public String getBookingStatus() { return bookingStatus; } public void setBookingStatus(String v) { this.bookingStatus = v; }
    public LocalDateTime getCreatedAt() { return createdAt; } public void setCreatedAt(LocalDateTime v) { this.createdAt = v; }
    public Room getRoom() { return room; } public void setRoom(Room v) { this.room = v; }
    public Employee getOrganiser() { return organiser; } public void setOrganiser(Employee v) { this.organiser = v; }
}
