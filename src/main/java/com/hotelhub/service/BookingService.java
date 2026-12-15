package com.hotelhub.service;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.BookingBuilder;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.InvalidBookingException;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RefundService;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.model.Guest;
import com.hotelhub.model.Room;
import com.hotelhub.payment.PaymentReceipt;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.RoomRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;

public class BookingService {
    private final BookingRepository bookings;
    private final RoomRepository rooms;
    private final PricingService pricing;
    private final Clock clock;
    private final PaymentService payments;
    private final RefundService refunds;

    public BookingService(BookingRepository bookings, RoomRepository rooms, PricingService pricing,
                          Clock clock, PaymentService payments, RefundService refunds) {
        this.bookings = bookings;
        this.rooms = rooms;
        this.pricing = pricing;
        this.clock = clock;
        this.payments = payments;
        this.refunds = refunds;
    }

    public void selectGateway(String name) {
        payments.selectGateway(name);
    }

    public PaymentReceipt pay(long id) {
        return payments.pay(findBooking(id));
    }

    public void cancel(long id) {
        refunds.cancel(findBooking(id));
    }

    public void checkIn(long id) {
        findBooking(id).checkIn(LocalDate.now(clock));
    }

    public void checkOut(long id) {
        findBooking(id).checkOut();
    }

    public void markNoShow(long id) {
        findBooking(id).markNoShow(LocalDate.now(clock));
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
