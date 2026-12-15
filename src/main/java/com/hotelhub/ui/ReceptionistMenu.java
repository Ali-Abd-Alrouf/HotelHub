package com.hotelhub.ui;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.command.CancelBookingCommand;
import com.hotelhub.command.CheckInCommand;
import com.hotelhub.command.CheckOutCommand;
import com.hotelhub.command.CommandHistory;
import com.hotelhub.command.CreateBookingCommand;
import com.hotelhub.events.Housekeeping;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.RoomRepository;
import com.hotelhub.service.BookingService;

import java.io.PrintStream;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

final class ReceptionistMenu {
    private final ConsoleInput input;
    private final PrintStream out;
    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final BookingService service;
    private final PaymentService payments;
    private final CommandHistory history;
    private final Housekeeping housekeeping;

    ReceptionistMenu(ConsoleInput input, PrintStream out, RoomRepository rooms, BookingRepository bookings,
                     BookingService service, PaymentService payments, CommandHistory history, Housekeeping housekeeping) {
        this.input = input;
        this.out = out;
        this.rooms = rooms;
        this.bookings = bookings;
        this.service = service;
        this.payments = payments;
        this.history = history;
        this.housekeeping = housekeeping;
    }

    void run() {
        input.menu("RECEPTIONIST", List.of("View rooms", "Create booking", "View bookings",
                "Pay for a booking", "Check in", "Check out", "Cancel booking", "Mark booking as no-show",
                "Undo", "Redo"), "Back", this::handle);
    }

    private void handle(int option) {
        switch (option) {
            case 1 -> viewRooms();
            case 2 -> create();
            case 3 -> viewBookings();
            case 4 -> pay(input.bookingId());
            case 5 -> {
                long id = input.bookingId();
                history.execute(new CheckInCommand(service, id));
                show(service.findBooking(id));
            }
            case 6 -> {
                long id = input.bookingId();
                history.execute(new CheckOutCommand(service, housekeeping, id));
                show(service.findBooking(id));
            }
            case 7 -> cancel(input.bookingId());
            case 8 -> {
                long id = input.bookingId();
                service.markNoShow(id);
                show(service.findBooking(id));
            }
            case 9 -> {
                history.undo();
                out.println("Undo successful.");
            }
            case 10 -> {
                history.redo();
                out.println("Redo successful.");
            }
        }
    }

    private void viewRooms() {
        out.printf(Locale.ROOT, "%-6s %-16s %s%n", "Room", "Type", "Status");
        for (Room room : rooms.findAll()) {
            out.printf(Locale.ROOT, "%-6d %-16s %s%n", room.getNumber(),
                    room.getClass().getSimpleName(), room.getStatus());
        }
    }

    private void create() {
        String name = input.required("Guest name");
        Email email = new Email(input.required("Email"));
        String phone = input.line("Phone (optional)");
        String membership = input.choose("Membership", List.of("REGULAR", "SILVER", "GOLD"));
        Guest guest = new Guest(name, email, phone, MembershipLevel.valueOf(membership));
        int number = input.number("Room number");
        LocalDate start = input.date("Check-in");
        LocalDate end = input.date("Check-out");
        var extras = EnumSet.noneOf(Extra.class);
        if (input.yes("Extra bed")) {
            extras.add(Extra.EXTRA_BED);
        }
        if (input.yes("Airport pickup")) {
            extras.add(Extra.AIRPORT_PICKUP);
        }
        if (input.yes("Late checkout")) {
            extras.add(Extra.LATE_CHECKOUT);
        }
        String requests = input.line("Special requests (optional)");
        var command = new CreateBookingCommand(service, guest, number, start, end, extras,
                requests.isBlank() ? null : requests);
        history.execute(command);
        out.println("Booking created.");
        show(service.findBooking(command.bookingId()));
    }

    private void viewBookings() {
        var all = bookings.findAll();
        if (all.isEmpty()) {
            out.println("No bookings.");
        }
        all.forEach(this::show);
    }

    private void show(Booking booking) {
        var dates = booking.getDates();
        out.printf(Locale.ROOT, "Booking #%d | %s | Room %d | %s%n", booking.getId(),
                booking.getGuest().getName(), booking.getRoom().getNumber(), booking.getStatus());
        out.printf(Locale.ROOT, "Check-in %s | Check-out %s | Nights %d | Total %.2f USD%n",
                dates.getCheckIn(), dates.getCheckOut(), dates.getNights(), booking.getTotal().amount());
        out.println("Extras: " + (booking.getExtras().isEmpty() ? "None" : EnumSet.copyOf(booking.getExtras())));
        if (booking.getSpecialRequests() != null) {
            out.println("Special requests: " + booking.getSpecialRequests());
        }
    }

    private void pay(long id) {
        var receipt = service.pay(id);
        out.printf(Locale.ROOT, "Payment successful via %s | %.2f USD | %s%n",
                payments.gatewayName(receipt.gateway()), receipt.paidAmount().amount(), receipt.reference());
        receipt.transactionId().ifPresent(transaction -> out.println("Transaction ID: " + transaction));
        show(service.findBooking(id));
    }

    private void cancel(long id) {
        history.execute(new CancelBookingCommand(service, id));
        Booking booking = service.findBooking(id);
        out.printf(Locale.ROOT, "Booking #%d cancelled. Refunded %.2f USD%n", id, booking.getRefundedAmount().amount());
        if (booking.hasPositiveRefund()) {
            var receipt = booking.getPaymentReceipt().orElseThrow();
            out.println("Refund provider: " + payments.gatewayName(receipt.gateway()));
        }
    }
}
