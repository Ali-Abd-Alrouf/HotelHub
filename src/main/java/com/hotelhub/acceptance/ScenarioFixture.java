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
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.RoomRepository;
import com.hotelhub.service.BookingService;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.Set;

import static com.hotelhub.booking.Extra.*;
import static com.hotelhub.model.MembershipLevel.*;

public final class ScenarioFixture {
    final RoomRepository rooms;
    final BookingRepository bookings;
    final PricingService pricing;
    final PaymentService payments;
    final AuditLog audit;
    final Housekeeping housekeeping;
    final ByteArrayOutputStream notifications;
    final BookingService service;
    final CommandHistory history;

    public ScenarioFixture(RoomRepository rooms, BookingRepository bookings, PricingService pricing,
            PaymentService payments, AuditLog audit, Housekeeping housekeeping,
            ByteArrayOutputStream notifications, BookingService service, CommandHistory history) {
        this.rooms = rooms;
        this.bookings = bookings;
        this.pricing = pricing;
        this.payments = payments;
        this.audit = audit;
        this.housekeeping = housekeeping;
        this.notifications = notifications;
        this.service = service;
        this.history = history;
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
