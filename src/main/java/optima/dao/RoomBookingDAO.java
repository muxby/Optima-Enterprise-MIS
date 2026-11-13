package optima.dao;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import optima.model.Employee;
import optima.model.Room;
import optima.model.RoomBooking;

public class RoomBookingDAO extends JdbcRepository<RoomBooking, String> {
    public RoomBookingDAO() {
        super("room_booking", "booking_id");
    }

    @Override
    protected String baseSelect() {
        return "select t.*, r.room_name, r.capacity, r.facilities, r.location, r.status, e.full_name as organiser_name "
                + "from room_booking t join room r on r.room_id = t.room_id "
                + "join employee e on e.employee_id = t.organiser_id";
    }

    @Override
    protected RoomBooking mapRow(ResultSet rs) throws SQLException {
        RoomBooking b = mapBooking(rs);
        b.setRoom(mapRoom(rs));
        return b;
    }

    private RoomBooking mapBooking(ResultSet rs) throws SQLException {
        RoomBooking b = new RoomBooking(rs.getString("booking_id"),
                new Employee(rs.getString("organiser_id"), rs.getString("organiser_name")),
                date(rs, "booking_date"), time(rs, "start_time"), time(rs, "end_time"));
        b.setTitle(rs.getString("title"));
        b.setAttendeeCount(rs.getInt("attendee_count"));
        b.setNotes(rs.getString("notes"));
        b.setBookingStatus(rs.getString("booking_status"));
        b.setCreatedAt(dateTime(rs, "created_at"));
        return b;
    }

    private Room mapRoom(ResultSet rs) throws SQLException {
        Room r = new Room(rs.getString("room_id"), rs.getString("room_name"), rs.getInt("capacity"));
        String facilities = rs.getString("facilities");
        List<String> list = new ArrayList<>();
        if (facilities != null) {
            for (String f : facilities.split(",")) {
                if (!f.isBlank()) {
                    list.add(f.trim());
                }
            }
        }
        r.setFacilities(list);
        r.setLocation(rs.getString("location"));
        r.setStatus(rs.getString("status"));
        return r;
    }

    public List<Room> findRoomsWithBookings(LocalDate date) {
        return findRooms(date, 0, List.of());
    }

    /** Active rooms that meet the capacity and facility filters, each with its bookings on the date. */
    public List<Room> findRooms(LocalDate date, int minimumCapacity, List<String> facilities) {
        List<Room> rooms = new ArrayList<>();
        for (Room r : query("select * from room where status = 'Active' and capacity >= ? order by capacity, room_name",
                this::mapRoom, minimumCapacity)) {
            boolean hasAll = facilities == null || facilities.stream().allMatch(
                    wanted -> r.getFacilities().stream().anyMatch(f -> f.equalsIgnoreCase(wanted.trim())));
            if (hasAll) {
                rooms.add(r);
            }
        }
        for (RoomBooking b : query(baseSelect() + " where t.booking_date = ? and t.booking_status = 'CONFIRMED' "
                + "order by t.start_time", this::mapRow, date)) {
            for (Room r : rooms) {
                if (r.getRoomId().equals(b.getRoom().getRoomId())) {
                    b.setRoom(r);
                    r.getBookings().add(b);
                }
            }
        }
        return rooms;
    }

    /**
     * Re-check inside the booking transaction: locks the room row so that two simultaneous
     * confirmations for the same room are serialised, then looks for a clashing booking.
     */
    public boolean existsOverlap(String roomId, LocalDate date, LocalTime startTime, LocalTime endTime) {
        queryOne("select room_id from room where room_id = ? for update", rs -> rs.getString(1), roomId);
        return exists("select 1 from room_booking where room_id = ? and booking_date = ? and booking_status = 'CONFIRMED' "
                + "and start_time < ? and end_time > ? limit 1", roomId, date, endTime, startTime);
    }

    /** Active rooms that are free for the whole slot. */
    public List<Room> findFreeAlternatives(LocalDate date, LocalTime startTime, LocalTime endTime) {
        return query("select * from room r where r.status = 'Active' and not exists (select 1 from room_booking b "
                + "where b.room_id = r.room_id and b.booking_date = ? and b.booking_status = 'CONFIRMED' "
                + "and b.start_time < ? and b.end_time > ?) order by r.capacity, r.room_name",
                this::mapRoom, date, endTime, startTime);
    }

    public List<RoomBooking> findUpcomingByOrganiser(String employeeId) {
        return query(baseSelect() + " where t.organiser_id = ? and t.booking_date >= ? and t.booking_status = 'CONFIRMED' "
                + "order by t.booking_date, t.start_time", this::mapRow, employeeId, LocalDate.now());
    }

    @Override
    public void save(RoomBooking b) {
        execute("insert into room_booking (booking_id, room_id, organiser_id, booking_date, start_time, end_time, title, "
                + "attendee_count, notes, booking_status, created_at) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                b.getBookingId(), b.getRoom().getRoomId(), b.getOrganiser().getEmployeeId(), b.getBookingDate(),
                b.getStartTime(), b.getEndTime(), b.getTitle(), b.getAttendeeCount(), b.getNotes(),
                b.getBookingStatus(), b.getCreatedAt());
    }

    @Override
    public void update(RoomBooking b) {
        execute("update room_booking set booking_status = ? where booking_id = ?", b.getBookingStatus(), b.getBookingId());
    }
}
