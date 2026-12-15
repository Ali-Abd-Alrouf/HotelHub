package com.hotelhub.service;

import com.hotelhub.pricing.PricingService;
import com.hotelhub.ui.Main;
import com.hotelhub.booking.Booking;
import com.hotelhub.booking.BookingBuilder;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.InvalidDateRangeException;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.model.DoubleRoom;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.repository.BookingRepository;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.repository.RoomRepository;
import com.hotelhub.rooms.DoubleRoomCreator;
import com.hotelhub.rooms.RoomLoader;
import com.hotelhub.rooms.SingleRoomCreator;
import com.hotelhub.rooms.SuiteRoomCreator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {
    private final Guest guest = new Guest("Ali", new Email("ali@example.com"), null, MembershipLevel.SILVER);
    private final LocalDate start = LocalDate.of(2025, 3, 10);
    private final LocalDate end = start.plusDays(3);
    private final BookingRepository bookings = new InMemoryBookingRepository();
    private final RoomRepository rooms = new InMemoryRoomRepository(new RoomLoader(Map.of(
            "SINGLE", new SingleRoomCreator(),
            "DOUBLE", new DoubleRoomCreator(),
            "SUITE", new SuiteRoomCreator()
    )).load());
    private final PricingService pricing = Main.createPricingService();
    private final Clock clock = Clock.fixed(Instant.parse("2025-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final BookingService service = Main.createBookingService(bookings, rooms, pricing, clock);

    @Test
    void l1RejectsMarch12To14WithoutChangingStoredBookings() {
        Booking first = service.createBooking(guest, 201, start, end);
        assertThrows(RoomNotAvailableException.class,
                () -> service.createBooking(guest, 201, start.plusDays(2), end.plusDays(1)));
        assertEquals(List.of(first), bookings.findAll());
    }

    @Test
    void l2AcceptsMarch13To15OnCheckoutDay() {
        Booking first = service.createBooking(guest, 201, start, end);
        Booking next = service.createBooking(guest, 201, end, end.plusDays(2));
        assertNotEquals(first.getId(), next.getId());
        assertEquals(List.of(first, next), bookings.findAll());
    }

    @Test
    void l3RejectsMaintenanceRoom302() {
        assertEquals(RoomStatus.MAINTENANCE, rooms.findByNumber(302).orElseThrow().getStatus());
        assertThrows(RoomNotAvailableException.class, () -> service.createBooking(guest, 302, start, end));
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void sameDatesAreAllowedForDifferentRooms() {
        service.createBooking(guest, 201, start, end);
        service.createBooking(guest, 202, start, end);
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void identicalDatesConflictEvenWithDistinctRoomObjects() {
        Room copy = new DoubleRoom(201, RoomStatus.AVAILABLE);
        Booking original = new BookingBuilder(bookings.nextId(), pricing).guest(guest).room(copy)
                .checkIn(start).checkOut(end).build();
        bookings.save(original);
        assertThrows(RoomNotAvailableException.class, () -> service.createBooking(guest, 201, start, end));
        assertEquals(List.of(original), bookings.findAll());
    }

    @ParameterizedTest
    @EnumSource(value = RoomStatus.class, names = {"AVAILABLE", "DIRTY", "OCCUPIED"})
    void reservesWithoutChangingPhysicalStatus(RoomStatus status) {
        Room room = new DoubleRoom(201, status);
        BookingService local = Main.createBookingService(bookings, new InMemoryRoomRepository(List.of(room)), pricing, clock);
        local.createBooking(guest, 201, start, end);
        local.createBooking(guest, 201, end.plusDays(1), end.plusDays(3));
        assertEquals(status, room.getStatus());
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void passesExtrasAndRequestsToBuilder() {
        Set<Extra> extras = Set.of(Extra.EXTRA_BED, Extra.AIRPORT_PICKUP);
        Booking booking = service.createBooking(guest, 201, start, end, extras, "Quiet room");
        assertEquals(extras, booking.getExtras());
        assertEquals("Quiet room", booking.getSpecialRequests());
        assertSame(booking, bookings.findById(booking.getId()).orElseThrow());
    }

    @Test
    void invalidDatesAndUnknownRoomsAreNeverSaved() {
        assertThrows(InvalidDateRangeException.class, () -> service.createBooking(guest, 201, end, start));
        assertThrows(RoomNotAvailableException.class, () -> service.createBooking(guest, 999, start, end));
        assertTrue(bookings.findAll().isEmpty());
    }
}
