package optima.model;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/** GRASP Information Expert + Creator: knows its bookings, checks overlaps and capacity, creates bookings. */
public class Room {
    private String roomId;
    private String roomName;
    private int capacity;
    private List<String> facilities = new ArrayList<>();
    private String location;
    private String status = "Active";
    private final List<RoomBooking> bookings = new ArrayList<>();

    public Room(String roomId, String roomName, int capacity) {
        this.roomId = roomId;
        this.roomName = roomName;
        this.capacity = capacity;
    }

    public boolean hasOverlap(LocalDate date, LocalTime startTime, LocalTime endTime) {
        return bookings.stream().anyMatch(b -> b.getBookingDate().equals(date) && b.overlaps(startTime, endTime));
    }

    public boolean fitsCapacity(int attendees) {
        return attendees > 0 && attendees <= capacity;
    }

    public RoomBooking createBooking(String bookingId, Employee organiser, LocalDate date, LocalTime startTime,
                                     LocalTime endTime, String details) {
        RoomBooking booking = new RoomBooking(bookingId, organiser, date, startTime, endTime);
        booking.setRoom(this);
        booking.setTitle(details);
        bookings.add(booking);
        return booking;
    }

    /** Booked slots of this room as text, e.g. "09:00-10:00 Sprint review". */
    public String describeBookings() {
        if (bookings.isEmpty()) {
            return "Free all day";
        }
        StringBuilder b = new StringBuilder();
        for (RoomBooking k : bookings) {
            if (!"CANCELLED".equals(k.getBookingStatus())) {
                b.append(b.length() == 0 ? "" : "; ").append(k.getStartTime()).append('-').append(k.getEndTime())
                        .append(' ').append(k.getTitle());
            }
        }
        return b.length() == 0 ? "Free all day" : b.toString();
    }

    @Override
    public String toString() {
        return roomName + " (" + capacity + " seats)";
    }

    public String getRoomId() { return roomId; } public void setRoomId(String v) { this.roomId = v; }
    public String getRoomName() { return roomName; } public void setRoomName(String v) { this.roomName = v; }
    public int getCapacity() { return capacity; } public void setCapacity(int v) { this.capacity = v; }
    public List<String> getFacilities() { return facilities; } public void setFacilities(List<String> v) { this.facilities = v; }
    public String getLocation() { return location; } public void setLocation(String v) { this.location = v; }
    public String getStatus() { return status; } public void setStatus(String v) { this.status = v; }
    public List<RoomBooking> getBookings() { return bookings; }
}
