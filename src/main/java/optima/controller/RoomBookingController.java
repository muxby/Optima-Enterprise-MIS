package optima.controller;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import optima.dao.RoomBookingDAO;
import optima.model.Employee;
import optima.model.Room;
import optima.model.RoomBooking;
import optima.model.UserAccount;
import optima.service.ConfigurationManager;
import optima.service.OperationResult;
import optima.service.SequenceGenerator;
import optima.service.ValidationResult;

/** GRASP Controller for UC-06 Book Meeting Room. */
public class RoomBookingController extends UseCaseController {
    private final RoomBookingDAO bookingDAO = new RoomBookingDAO();
    private final ConfigurationManager cfg = ConfigurationManager.getInstance();
    private final SequenceGenerator seq = new SequenceGenerator();
    private List<Room> rooms = new ArrayList<>();
    private List<Room> suggestions = new ArrayList<>();
    private LocalDate date = LocalDate.now();
    private Room room;
    private LocalTime slotStart;
    private LocalTime slotEnd;
    private String title;
    private int attendeeCount;
    private String notes;
    private boolean validated;
    private ValidationResult slotResult = new ValidationResult();

    public RoomBookingController(UserAccount currentUser) {
        super(currentUser);
    }

    public List<Room> openMeetingRooms() {
        requirePermission(Modules.ROOM_BOOKING, Modules.VIEW);
        date = LocalDate.now();
        rooms = bookingDAO.findRoomsWithBookings(date);
        return rooms;
    }

    public List<Room> selectDateAndOptionalFilters(LocalDate date, int minimumCapacity, List<String> facilities) {
        requirePermission(Modules.ROOM_BOOKING, Modules.VIEW);
        this.date = date == null ? LocalDate.now() : date;
        this.room = null;
        this.validated = false;
        rooms = bookingDAO.findRooms(this.date, Math.max(0, minimumCapacity), facilities == null ? List.of() : facilities);
        return rooms;
    }

    /** room is the room ID of one of the rooms last listed. */
    public void selectRoomAndTime(String room, LocalTime startTime, LocalTime endTime) {
        this.room = rooms.stream().filter(r -> r.getRoomId().equals(room)).findFirst().orElse(null);
        this.slotStart = startTime;
        this.slotEnd = endTime;
        this.validated = false;
    }

    public ValidationResult enterMeetingDetails(String title, int attendeeCount, String notes) {
        requirePermission(Modules.ROOM_BOOKING, Modules.CREATE);
        this.title = title == null ? "" : title.trim();
        this.attendeeCount = attendeeCount;
        this.notes = notes;
        this.validated = false;
        suggestions = new ArrayList<>();
        slotResult = new ValidationResult();
        if (room == null || slotStart == null || slotEnd == null) {
            slotResult.addError("slot", "Select a room and a start and end time first.");
            flagInvalidFields(slotResult);
            return slotResult;
        }
        if (this.title.isEmpty()) {
            slotResult.addError("title", "A meeting title is required.");
        }
        boolean needAlternatives = false;
        String hours = cfg.getValue("OFFICE_HOURS");
        if (validateSlot(date, slotStart, slotEnd, hours)) {
            if (room.hasOverlap(date, slotStart, slotEnd)) {
                slotResult.addError("slot", room.getRoomName() + " is already booked during this time.");
                needAlternatives = true;
            }
        }
        if (!room.fitsCapacity(attendeeCount)) {
            slotResult.addError("attendees", attendeeCount <= 0 ? "Enter the number of attendees."
                    : room.getRoomName() + " seats only " + room.getCapacity() + ".");
            needAlternatives = attendeeCount > 0;
        }
        if (needAlternatives) {
            for (Room alternative : bookingDAO.findFreeAlternatives(date, slotStart, slotEnd)) {
                if (alternative.fitsCapacity(attendeeCount) && !alternative.getRoomId().equals(room.getRoomId())) {
                    suggestions.add(alternative);
                }
            }
        }
        validated = slotResult.isValid();
        if (!validated) {
            flagInvalidFields(slotResult);
        }
        return slotResult;
    }

    /** Free rooms of sufficient capacity suggested after an overlap or capacity problem. */
    public List<Room> getSuggestions() {
        return suggestions;
    }

    /** Office hours, future slot and duration limit; errors go to the current validation result. */
    private boolean validateSlot(LocalDate date, LocalTime startTime, LocalTime endTime, String hours) {
        int before = slotResult.getErrors().size();
        if (!endTime.isAfter(startTime)) {
            slotResult.addError("time", "The end time must be after the start time.");
            return false;
        }
        if (!LocalDateTime.of(date, startTime).isAfter(LocalDateTime.now())) {
            slotResult.addError("time", "The slot must be in the future.");
        }
        try {
            String[] parts = hours.split("-");
            LocalTime open = LocalTime.parse(parts[0].trim());
            LocalTime close = LocalTime.parse(parts[1].trim());
            if (startTime.isBefore(open) || endTime.isAfter(close)) {
                slotResult.addError("time", "Bookings must be within office hours (" + hours + ").");
            }
        } catch (RuntimeException e) {
            slotResult.addError("time", "Office hours are not configured correctly (OFFICE_HOURS).");
        }
        int maxHours = cfg.getInt("MAX_BOOKING_HOURS");
        if (maxHours > 0 && Duration.between(startTime, endTime).toMinutes() > maxHours * 60L) {
            slotResult.addError("time", "A booking may not be longer than " + maxHours + " hours.");
        }
        return slotResult.getErrors().size() == before;
    }

    public OperationResult confirmBooking() {
        requirePermission(Modules.ROOM_BOOKING, Modules.CREATE);
        Employee organiser = requireEmployee();
        if (!validated || room == null) {
            return OperationResult.fail("Enter and validate the meeting details first.");
        }
        RoomBooking booking;
        tx.begin();
        try {
            boolean clash = bookingDAO.existsOverlap(room.getRoomId(), date, slotStart, slotEnd);
            if (clash) {
                tx.rollback(); // ext. 9a: the slot was taken meanwhile
                validated = false;
                return OperationResult.fail("The slot was booked by someone else a moment ago. Please choose another slot.");
            }
            String bookingId = seq.nextId("BK");
            booking = room.createBooking(bookingId, organiser, date, slotStart, slotEnd, title);
            booking.setAttendeeCount(attendeeCount);
            booking.setNotes(notes);
            bookingDAO.save(booking);
            tx.commit();
        } catch (RuntimeException e) {
            tx.rollback();
            throw e;
        }
        validated = false;
        Map<String, Object> data = new HashMap<>();
        data.put("room", room.getRoomName());
        data.put("date", date);
        data.put("time", slotStart + " - " + slotEnd);
        return OperationResult.ok(booking.getBookingId(), data);
    }

    public LocalDate getDate() {
        return date;
    }

    // ---- the organiser's own bookings ---------------------------------------------------------

    public List<RoomBooking> openMyBookings() {
        return bookingDAO.findUpcomingByOrganiser(requireEmployee().getEmployeeId());
    }

    public OperationResult cancelBooking(String bookingId) {
        RoomBooking booking = bookingDAO.findById(bookingId);
        if (booking == null || !booking.getOrganiser().getEmployeeId().equals(requireEmployee().getEmployeeId())) {
            reportNotFound();
            return OperationResult.fail(getLastMessage());
        }
        booking.cancel();
        bookingDAO.update(booking);
        return OperationResult.ok(bookingId, null);
    }
}
