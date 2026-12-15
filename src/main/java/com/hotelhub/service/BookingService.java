package com.hotelhub.service;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.BookingBuilder;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.InvalidBookingException;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RefundService;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.events.BookingEvent;
import com.hotelhub.events.BookingEvent.Action;
import com.hotelhub.events.BookingEvents;
import com.hotelhub.model.Guest;
import com.hotelhub.model.Room;
import com.hotelhub.payment.PaymentReceipt;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.RoomRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

public class BookingService {
    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final PricingService pricing;
    private final Clock clock;
    private final PaymentService payments;
    private final RefundService refunds;
    private final BookingEvents events;

    public BookingService(BookingRepository bookings, RoomRepository rooms, PricingService pricing,
                          Clock clock, PaymentService payments, RefundService refunds, BookingEvents events) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.pricing = pricing;
        this.clock = clock;
        this.payments = payments;
        this.refunds = refunds;
        this.events = events;
    }

    public void selectGateway(String name) {
        payments.selectGateway(name);
    }

    public PaymentReceipt pay(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        PaymentReceipt receipt = payments.pay(booking);
        publish(booking, previous, Action.PAYMENT_CONFIRMED);
        return receipt;
    }

    public void cancel(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        refunds.cancel(booking);
        publish(booking, previous, Action.CANCELLED);
    }

    public void checkIn(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.checkIn(LocalDate.now(clock));
        publish(booking, previous, Action.CHECKED_IN);
    }

    public UUID checkOut(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.checkOut();
        return publish(booking, previous, Action.CHECKED_OUT);
    }

    public void markNoShow(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.markNoShow(LocalDate.now(clock));
        publish(booking, previous, Action.NO_SHOW);
    }

    private UUID publish(Booking booking, String previous, Action action) {
        Guest guest = booking.getGuest();
        UUID eventId = UUID.randomUUID();
        events.publish(new BookingEvent(eventId, booking.getId(), guest.getEmail(),
                guest.hasPhone() ? guest.getPhone() : null, booking.getRoom().getNumber(),
                previous, booking.getStatus(), action, clock.instant()));
        return eventId;
    }

    private Booking findBooking(long id) {
        return bookings.findById(id)
                .orElseThrow(() -> new InvalidBookingException("Booking " + id + " not found"));
    }

    public Booking createBooking(Guest guest, int roomNumber, LocalDate checkIn, LocalDate checkOut) {
        return createBooking(guest, roomNumber, checkIn, checkOut, Set.of(), null);
    }

    public Booking createBooking(Guest guest, int roomNumber, LocalDate checkIn, LocalDate checkOut,
                                 Set<Extra> extras, String specialRequests) {
        Room room = rooms.findByNumber(roomNumber)
                .orElseThrow(() -> new RoomNotAvailableException(roomNumber, "room not found"));

        BookingBuilder builder = new BookingBuilder(bookings.nextId(), pricing)
                .guest(guest)
                .room(room)
                .checkIn(checkIn)
                .checkOut(checkOut)
                .specialRequests(specialRequests);
        if (extras != null) {
            extras.forEach(builder::extra);
        }

        Booking booking = builder.build();
        ensureAvailable(booking);
        bookings.save(booking);
        publish(booking, null, Action.CREATED);
        return booking;
    }

    private void ensureAvailable(Booking requested) {
        int number = requested.getRoom().getNumber();
        for (Booking existing : bookings.findAll()) {
            if (existing.getRoom().getNumber() == number
                    && existing.blocksAvailability()
                    && existing.getDates().overlaps(requested.getDates())) {
                throw new RoomNotAvailableException(number, "already reserved for overlapping dates");
            }
        }
    }
}
