package com.hotelhub.acceptance;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.command.CancelBookingCommand;
import com.hotelhub.command.CheckInCommand;
import com.hotelhub.command.CheckOutCommand;
import com.hotelhub.command.CommandHistory;
import com.hotelhub.command.CreateBookingCommand;
import com.hotelhub.events.AuditLog;
import com.hotelhub.events.Housekeeping;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryCleaningTaskRepository;
import com.hotelhub.repository.RoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;

import static com.hotelhub.booking.Extra.*;
import static com.hotelhub.model.MembershipLevel.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class ScenarioFixture {
    final RoomRepository rooms = Main.loadRooms();
    final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    final PricingService pricing = Main.createPricingService();
    final PaymentService payments = Main.createPaymentService();
    final AuditLog audit = new AuditLog();
    final Housekeeping housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
    final ByteArrayOutputStream notifications = new ByteArrayOutputStream();
    final BookingService service;
    final CommandHistory history;

    ScenarioFixture(LocalDate today) {
        Clock clock = Clock.fixed(today.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        history = new CommandHistory(audit, clock);
        service = Main.createBookingService(bookings, rooms, pricing, clock,
                housekeeping, audit, payments, new PrintStream(notifications, true, UTF_8), System.err);
    }

    static LocalDate date(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    static String usd(Money value) {
        return value.amount().toPlainString() + " USD";
    }

    static Guest guest(MembershipLevel level, String phone) {
        return new Guest("Ahmad", new Email("ahmad@mail.com"), phone, level);
    }

    Booking book(Guest guest, int room, LocalDate arrival, LocalDate departure, Extra... extras) {
        var command = new CreateBookingCommand(service, guest, room, arrival, departure, Set.of(extras), null);
        history.execute(command);
        return service.findBooking(command.bookingId());
    }

    Booking p1() {
        return book(guest(REGULAR, "0590000000"), 101, date(3, 10), date(3, 13));
    }

    Booking p3() {
        return book(guest(GOLD, null), 301, date(7, 1), date(7, 9), AIRPORT_PICKUP, LATE_CHECKOUT);
    }

    void cancel(Booking booking) {
        history.execute(new CancelBookingCommand(service, booking.getId()));
    }

    Booking checkedOutStay() {
        Booking booking = p1();
        long id = booking.getId();
        service.pay(id);
        history.execute(new CheckInCommand(service, id));
        history.execute(new CheckOutCommand(service, housekeeping, id));
        return service.findBooking(id);
    }
}
