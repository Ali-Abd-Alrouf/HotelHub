package com.hotelhub.repository;

import com.hotelhub.ui.Main;
import com.hotelhub.booking.Booking;
import com.hotelhub.booking.BookingBuilder;
import com.hotelhub.booking.InvalidBookingException;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.model.SingleRoom;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryTest {
    private final BookingRepository bookings = new InMemoryBookingRepository();
    private final Room room = new SingleRoom(101, RoomStatus.AVAILABLE);

    private Booking booking(long id) {
        Guest guest = new Guest("Lina", new Email("lina@example.com"), null, MembershipLevel.REGULAR);
        return new BookingBuilder(id, Main.createPricingService()).room(room).guest(guest)
                .checkIn(LocalDate.of(2025, 3, 10)).checkOut(LocalDate.of(2025, 3, 13)).build();
    }

    @Test
    void savesFindsListsAndRemoves() {
        Booking booking = booking(bookings.nextId());
        bookings.save(booking);
        assertSame(booking, bookings.findById(booking.getId()).orElseThrow());
        assertEquals(List.of(booking), bookings.findAll());
        assertThrows(UnsupportedOperationException.class, () -> bookings.findAll().clear());
        bookings.remove(booking.getId());
        assertTrue(bookings.findById(booking.getId()).isEmpty());
        assertTrue(bookings.findAll().isEmpty());
        assertNotEquals(booking.getId(), bookings.nextId());
    }

    @Test
    void generatesDistinctIdsBeforeSave() {
        assertNotEquals(bookings.nextId(), bookings.nextId());
    }

    @Test
    void duplicateIdsCannotOverwriteBookings() {
        Booking original = booking(10);
        bookings.save(original);
        assertThrows(InvalidBookingException.class, () -> bookings.save(booking(10)));
        assertSame(original, bookings.findById(10).orElseThrow());
        assertTrue(bookings.nextId() > 10);
    }

    @Test
    void findsRoomsByNumberAndPreservesOrder() {
        Room second = new SingleRoom(102, RoomStatus.DIRTY);
        RoomRepository rooms = new InMemoryRoomRepository(List.of(room, second));
        assertSame(second, rooms.findByNumber(102).orElseThrow());
        assertTrue(rooms.findByNumber(999).isEmpty());
        assertEquals(List.of(room, second), rooms.findAll());
        assertThrows(UnsupportedOperationException.class, () -> rooms.findAll().clear());
    }
}
