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
import com.hotelhub.events.Housekeeping;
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

    public UUID cancel(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        UUID cancellation = refunds.cancel(booking);
        publish(booking, previous, Action.CANCELLED);
        return cancellation;
    }

    public UUID checkIn(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        UUID checkedIn = booking.checkIn(LocalDate.now(clock));
        publish(booking, previous, Action.CHECKED_IN);
        return checkedIn;
    }

    public UUID checkOut(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        UUID checkout = booking.checkOut();
        publish(booking, previous, Action.CHECKED_OUT, checkout, booking.getStatus());
        return checkout;
    }

    public void markNoShow(long id) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.markNoShow(LocalDate.now(clock));
        publish(booking, previous, Action.NO_SHOW);
    }

    private void publish(Booking booking, String previous, Action action) {
        publish(booking, previous, action, UUID.randomUUID(), booking.getStatus());
    }

    private void publish(Booking booking, String previous, Action action, UUID eventId, String result) {
        Guest guest = booking.getGuest();
        events.publish(new BookingEvent(eventId, booking.getId(), guest.getEmail(),
                guest.hasPhone() ? guest.getPhone() : null, booking.getRoom().getNumber(),
                previous, result, action, clock.instant()));
    }

    public Booking findBooking(long id) {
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

    public void requireCurrentState(long id, UUID expected) {
        findBooking(id).requireCurrentState(expected);
    }

    public void undoCreation(Booking original) {
        if (findBooking(original.getId()) != original) {
            throw new InvalidBookingException("The original reservation has been replaced");
        }
        original.requireRemovable();
        bookings.remove(original.getId());
        publish(original, original.getStatus(), Action.CREATION_UNDONE, UUID.randomUUID(), "REMOVED");
    }

    public void restoreCreation(Booking original) {
        original.requireRemovable();
        ensureAvailable(original);
        bookings.save(original);
        publish(original, null, Action.CREATION_RESTORED);
    }

    public void undoCheckIn(long id, UUID expected) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.undoCheckIn(expected);
        publish(booking, previous, Action.CHECK_IN_UNDONE);
    }

    public void undoCheckOut(long id, UUID checkout, Housekeeping housekeeping) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.validateCheckoutUndo(checkout);
        ensureAvailable(booking);
        housekeeping.withdrawCheckoutTask(checkout, id, booking.getRoom());
        booking.undoCheckOut(checkout);
        publish(booking, previous, Action.CHECK_OUT_UNDONE);
    }

    public UUID undoCancellation(long id, UUID expected) {
        Booking booking = findBooking(id);
        String previous = booking.getStatus();
        booking.validateCancellationUndo(expected);
        ensureAvailable(booking);
        UUID restored = booking.undoCancellation(expected);
        publish(booking, previous, Action.CANCELLATION_UNDONE);
        return restored;
    }

    private void ensureAvailable(Booking requested) {
        int number = requested.getRoom().getNumber();
        if (rooms.findByNumber(number).orElse(null) != requested.getRoom() || !requested.getRoom().isBookable()) {
            throw new RoomNotAvailableException(number, "original room is unavailable");
        }
        for (Booking existing : bookings.findAll()) {
            if (existing.getRoom().getNumber() == number
                    && existing.blocksAvailability()
                    && existing.getDates().overlaps(requested.getDates())) {
                throw new RoomNotAvailableException(number, "already reserved for overlapping dates");
            }
        }
    }
}
