package optima.ui;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import optima.controller.RoomBookingController;
import optima.model.Room;
import optima.model.RoomBooking;
import optima.model.UserAccount;
import optima.service.OperationResult;
import optima.service.ValidationResult;

/** Boundary of UC-06 Book Meeting Room. */
public class MeetingRoomView extends BaseView {
    private RoomBookingController controller;
    private final DatePicker date = Ui.datePicker(LocalDate.now());
    private final TextField minCapacity = new TextField();
    private final TextField facilities = new TextField();
    private final TableView<Room> rooms = new Ui.Cols<Room>()
            .add("Room", Room::getRoomName)
            .add("Seats", Room::getCapacity)
            .add("Facilities", r -> String.join(", ", r.getFacilities()))
            .add("Location", Room::getLocation)
            .add("Booked on this date", Room::describeBookings).build("No room matches these filters");
    private final ComboBox<LocalTime> start = Ui.combo("Start");
    private final ComboBox<LocalTime> end = Ui.combo("End");
    private final TextField meetingTitle = new TextField();
    private final TextField attendees = new TextField();
    private final TextField notes = new TextField();
    private final TableView<RoomBooking> mine = new Ui.Cols<RoomBooking>()
            .add("Booking", RoomBooking::getBookingId)
            .add("Room", b -> b.getRoom().getRoomName())
            .add("Date", RoomBooking::getBookingDate)
            .add("From", RoomBooking::getStartTime)
            .add("To", RoomBooking::getEndTime)
            .add("Title", RoomBooking::getTitle)
            .add("Attendees", RoomBooking::getAttendeeCount).build("You have no upcoming bookings");
    private boolean validated;

    public MeetingRoomView(UserAccount user) {
        super("Meeting Rooms", user);
    }

    @Override
    protected void bindController() {
        controller = new RoomBookingController(currentUser);
    }

    @Override
    public void show() {
        minCapacity.setPromptText("Min. seats");
        minCapacity.setPrefWidth(90);
        facilities.setPromptText("Facilities, for example Projector, Whiteboard");
        facilities.setPrefWidth(300);
        start.getItems().setAll(Ui.timeSlots());
        end.getItems().setAll(Ui.timeSlots());
        rooms.setPrefHeight(190);
        mine.setPrefHeight(160);
        date.setOnAction(e -> applyFilters());
        GridPane form = Ui.form();
        Ui.row(form, "Time", Ui.bar(start, new Label("to"), end));
        Ui.row(form, "Meeting title", meetingTitle);
        Ui.row(form, "Number of attendees", attendees);
        Ui.row(form, "Notes (optional)", notes);
        setContent(Ui.section("1. Choose a date and a room", Ui.bar(new Label("Date"), date, minCapacity, facilities,
                        button("Show rooms", this::applyFilters)), rooms),
                Ui.section("2. Book the selected room", form, Ui.bar(primary("Book room", this::book))),
                Ui.section("My upcoming bookings", mine, Ui.bar(button("Cancel selected booking", this::cancel))));
        openMeetingRooms();
    }

    public void openMeetingRooms() {
        attempt(() -> {
            rooms.getItems().setAll(controller.openMeetingRooms());
            mine.getItems().setAll(controller.openMyBookings());
        });
    }

    private void applyFilters() {
        List<String> wanted = new ArrayList<>();
        for (String f : facilities.getText().split(",")) {
            if (!f.isBlank()) {
                wanted.add(f.trim());
            }
        }
        selectDateAndOptionalFilters(date.getValue(), Ui.integer(minCapacity.getText(), 0), wanted);
    }

    public void selectDateAndOptionalFilters(LocalDate date, int minimumCapacity, List<String> facilities) {
        attempt(() -> rooms.getItems().setAll(controller.selectDateAndOptionalFilters(date, minimumCapacity, facilities)));
    }

    /** Validates the slot, shows the review step, then books. */
    private void book() {
        Room room = rooms.getSelectionModel().getSelectedItem();
        if (room == null) {
            showError("Select a room in the table first.");
            return;
        }
        selectRoomAndTime(room.getRoomId(), start.getValue(), end.getValue());
        enterMeetingDetails(meetingTitle.getText(), Ui.integer(attendees.getText(), 0), notes.getText());
        if (validated && confirm("Book " + room.getRoomName() + "?", Ui.fmt(controller.getDate()) + ", " + start.getValue()
                + " to " + end.getValue() + "\n" + meetingTitle.getText().trim() + " - " + attendees.getText().trim()
                + " attendee(s)")) {
            confirmBooking();
        }
    }

    public void selectRoomAndTime(String room, LocalTime startTime, LocalTime endTime) {
        attempt(() -> controller.selectRoomAndTime(room, startTime, endTime));
    }

    public void enterMeetingDetails(String title, int attendeeCount, String notes) {
        validated = false;
        attempt(() -> {
            ValidationResult result = controller.enterMeetingDetails(title, attendeeCount, notes);
            validated = result.isValid();
            if (!validated && !controller.getSuggestions().isEmpty()) {
                StringBuilder b = new StringBuilder(describe(result)).append("\nFree at this time: ");
                for (Room r : controller.getSuggestions()) {
                    b.append(r).append("   ");
                }
                showError(b.toString());
            } else {
                displayResult(result);
            }
        });
    }

    public void confirmBooking() {
        attempt(() -> {
            OperationResult result = controller.confirmBooking();
            applyFilters();
            mine.getItems().setAll(controller.openMyBookings());
            displayResult(result);
            if (result.isSuccess()) {
                meetingTitle.clear();
                attendees.clear();
                notes.clear();
                ok("Booked " + result.get("room") + " on " + Ui.fmt(result.get("date")) + ", " + result.get("time")
                        + ". Booking " + result.getReference() + ".");
            }
        });
    }

    private void cancel() {
        RoomBooking b = mine.getSelectionModel().getSelectedItem();
        if (b == null) {
            showError("Select one of your bookings first.");
        } else if (confirm("Cancel booking " + b.getBookingId() + "?", b.getTitle() + " in " + b.getRoom().getRoomName()
                + " on " + Ui.fmt(b.getBookingDate()))) {
            OperationResult result = controller.cancelBooking(b.getBookingId());
            applyFilters();
            mine.getItems().setAll(controller.openMyBookings());
            displayResult(result);
            if (result.isSuccess()) {
                ok("Booking " + b.getBookingId() + " was cancelled.");
            }
        }
    }
}
