package com.hotelhub.acceptance;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.InvalidBookingException;
import com.hotelhub.booking.InvalidStateTransitionException;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.command.CheckInCommand;
import com.hotelhub.events.AuditLog;
import com.hotelhub.events.BookingEvent.Action;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.InvalidEmailException;
import com.hotelhub.ui.Main;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.hotelhub.acceptance.ScenarioFixture.*;
import static com.hotelhub.acceptance.ScenarioResult.evaluate;
import static com.hotelhub.model.MembershipLevel.REGULAR;
import static java.nio.charset.StandardCharsets.UTF_8;

final class LifecycleScenarios {
    private ScenarioFixture stay;
    private Booking checkedOut;
    private ScenarioFixture reversal;
    private Booking undoBooking;
    private UUID originalTask;

    List<ScenarioResult> lifecycle() {
        return List.of(
                evaluate("L1", "Overlapping dates",
                        "Room 201 is unavailable: already reserved for overlapping dates", this::overlap),
                evaluate("L2", "Adjacent dates", "2 bookings, second PENDING", () -> {
                    var fixture = march10();
                    reserve(fixture, 201, 10, 13);
                    Booking next = reserve(fixture, 201, 13, 15);
                    return fixture.bookings.findAll().size() + " bookings, second " + next.getStatus();
                }),
                evaluate("L3", "Maintenance", "MAINTENANCE, Room 302 is unavailable: under maintenance",
                        this::maintenance),
                evaluate("L4", "Unpaid arrival",
                        "Cannot check in while booking is PENDING: operation not allowed, PENDING", this::unpaid),
                evaluate("L5", "Full stay",
                        "CHECKED_OUT, DIRTY, tasks=1, email=4, SMS=4, audit=4", this::fullStay),
                evaluate("L6", "Clean L5 room", "AVAILABLE, completed=true, pending=0", this::clean),
                evaluate("L7", "Phone absent", "CONFIRMED, email=1, SMS=0", this::noPhone),
                evaluate("L8", "Invalid email", "Expected an email address such as name@example.com",
                        this::invalidEmail)
        );
    }

    private ScenarioFixture march10() {
        return Main.createScenario(date(3, 10));
    }

    private Booking reserve(ScenarioFixture fixture, int room, int start, int end) {
        return fixture.book(guest(REGULAR, null), room, date(3, start), date(3, end));
    }

    private String overlap() {
        var fixture = march10();
        reserve(fixture, 201, 10, 13);
        try {
            return reserve(fixture, 201, 12, 14).getStatus();
        } catch (RoomNotAvailableException rejected) {
            return rejected.getMessage();
        }
    }

    private String maintenance() {
        var fixture = march10();
        var status = fixture.rooms.findByNumber(302).orElseThrow().getStatus();
        try {
            return reserve(fixture, 302, 10, 13).getStatus();
        } catch (RoomNotAvailableException rejected) {
            return status + ", " + rejected.getMessage();
        }
    }

    private String unpaid() {
        var fixture = march10();
        Booking booking = fixture.p1();
        try {
            fixture.history.execute(new CheckInCommand(fixture.service, booking.getId()));
            return booking.getStatus();
        } catch (InvalidStateTransitionException rejected) {
            return rejected.getMessage() + ", " + booking.getStatus();
        }
    }

    private String fullStay() {
        stay = march10();
        checkedOut = stay.checkedOutStay();
        var entries = stay.audit.lifecycleEntries();
        List<String> states = List.of("PENDING", "CONFIRMED", "CHECKED_IN", "CHECKED_OUT");
        List<Action> actions = List.of(Action.CREATED, Action.PAYMENT_CONFIRMED, Action.CHECKED_IN, Action.CHECKED_OUT);
        boolean correctAudit = entries.stream().map(AuditLog.LifecycleEntry::newState).toList().equals(states)
                && entries.stream().map(AuditLog.LifecycleEntry::action).toList().equals(actions)
                && entries.stream().allMatch(e -> e.bookingId() == checkedOut.getId() && e.roomNumber() == 101);
        return summary(stay, checkedOut) + notifications(stay, checkedOut, states)
                + ", audit=" + (correctAudit ? entries.size() : entries);
    }

    private String notifications(ScenarioFixture fixture, Booking booking, List<String> states) {
        var lines = fixture.notifications.toString(UTF_8).lines().toList();
        List<String> expected = new ArrayList<>();
        for (String state : states) {
            String body = "Booking #" + booking.getId() + " - Room 101 - " + state;
            expected.add("[EMAIL] To: ahmad@mail.com");
            expected.add(body);
            if (booking.getGuest().hasPhone()) {
                expected.add("[SMS] To: 0590000000");
                expected.add(body);
            }
        }
        long emails = lines.stream().filter(line -> line.startsWith("[EMAIL]")).count();
        long texts = lines.stream().filter(line -> line.startsWith("[SMS]")).count();
        return ", email=" + emails + ", SMS=" + texts + (lines.equals(expected) ? "" : ", messages=" + lines);
    }

    private String clean() {
        var task = stay.housekeeping.pendingTasks().get(0);
        stay.housekeeping.completeTask(task.getId());
        return checkedOut.getRoom().getStatus() + ", completed=" + task.isCompleted()
                + ", pending=" + stay.housekeeping.pendingTasks().size();
    }

    private String noPhone() {
        var fixture = march10();
        Booking booking = reserve(fixture, 101, 10, 13);
        fixture.notifications.reset();
        fixture.service.pay(booking.getId());
        return booking.getStatus() + notifications(fixture, booking, List.of("CONFIRMED"));
    }

    private String invalidEmail() {
        try {
            return new Guest("Ahmad", new Email("ahmad.mail.com"), null, REGULAR).getEmail().value();
        } catch (InvalidEmailException rejected) {
            return rejected.getMessage();
        }
    }

    List<ScenarioResult> undoRedo() {
        return List.of(
                evaluate("U1", "Undo checkout", "CHECKED_IN, OCCUPIED, tasks=0", () -> {
                    reversal = march10();
                    undoBooking = reversal.checkedOutStay();
                    originalTask = reversal.housekeeping.pendingTasks().get(0).getId();
                    reversal.history.undo();
                    return summary(reversal, undoBooking);
                }),
                evaluate("U2", "Redo checkout", "CHECKED_OUT, DIRTY, tasks=1, fresh=true", () -> {
                    reversal.history.redo();
                    var tasks = reversal.housekeeping.pendingTasks();
                    boolean fresh = tasks.size() == 1 && !tasks.get(0).getId().equals(originalTask);
                    return summary(reversal, undoBooking) + ", fresh=" + fresh;
                }),
                evaluate("U3", "Undo refunded cancellation",
                        "Cannot undo cancellation because a refund has already been issued, CANCELLED, 174.00 USD -> 174.00 USD",
                        this::refusedUndo)
        );
    }

    private String summary(ScenarioFixture fixture, Booking booking) {
        var tasks = fixture.housekeeping.listTasks();
        String result = booking.getStatus() + ", " + fixture.rooms.findByNumber(101).orElseThrow().getStatus()
                + ", tasks=" + tasks.size();
        if (tasks.stream().anyMatch(t -> t.isCompleted() || t.getRoomNumber() != 101
                || t.getBookingId() != booking.getId())) {
            return result + " (completed or unrelated task)";
        }
        return result;
    }

    private String refusedUndo() {
        var fixture = Main.createScenario(date(3, 1));
        Booking booking = fixture.p1();
        fixture.service.pay(booking.getId());
        fixture.cancel(booking);
        String before = usd(booking.getRefundedAmount());
        try {
            fixture.history.undo();
            return "Undo succeeded, " + booking.getStatus();
        } catch (InvalidBookingException refused) {
            return refused.getMessage() + ", " + booking.getStatus() + ", " + before
                    + " -> " + usd(booking.getRefundedAmount());
        }
    }
}
