package com.hotelhub.booking;

import com.hotelhub.ui.Main;
import com.hotelhub.model.DoubleRoom;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static com.hotelhub.booking.Extra.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingBuilderTest {
    private final Guest guest = new Guest("Dana", new Email("dana@example.com"), null, MembershipLevel.GOLD);
    private final Room room = new DoubleRoom(201, RoomStatus.AVAILABLE);
    private final LocalDate start = LocalDate.of(2025, 3, 10);
    private final LocalDate end = start.plusDays(3);

    private BookingBuilder builder() {
        return new BookingBuilder(7, Main.createPricingService())
                .guest(guest).room(room).checkIn(start).checkOut(end);
    }

    @Test
    void buildsWithOnlyRequiredFields() {
        Booking booking = builder().build();
        assertEquals(7, booking.getId());
        assertSame(guest, booking.getGuest());
        assertSame(room, booking.getRoom());
        assertEquals(new DateRange(start, end), booking.getDates());
        assertTrue(booking.getExtras().isEmpty());
        assertNull(booking.getSpecialRequests());
    }

    @Test
    void acceptsAllExtrasAndFreeText() {
        Booking booking = builder().lateCheckout().extraBed().airportPickup()
                .specialRequests("Quiet room, please").build();
        assertEquals(Set.of(EXTRA_BED, AIRPORT_PICKUP, LATE_CHECKOUT), booking.getExtras());
        assertEquals("Quiet room, please", booking.getSpecialRequests());
    }

    @Test
    void orderAndRepetitionDoNotChangeSelection() {
        Set<Extra> expected = Set.of(AIRPORT_PICKUP, EXTRA_BED);
        assertEquals(expected, builder().airportPickup().extraBed().airportPickup().build().getExtras());
        assertEquals(expected, builder().extraBed().airportPickup().build().getExtras());
    }

    @Test
    void freezesSelectionAndRequestsAtBuildTime() {
        BookingBuilder builder = builder().extraBed().specialRequests("Top floor");
        Booking booking = builder.build();
        builder.lateCheckout().specialRequests("Ground floor").checkOut(end.plusDays(1));
        assertEquals(Set.of(EXTRA_BED), booking.getExtras());
        assertThrows(UnsupportedOperationException.class, () -> booking.getExtras().add(LATE_CHECKOUT));
        assertEquals("Top floor", booking.getSpecialRequests());
        assertEquals(end, booking.getDates().getCheckOut());
    }

    @Test
    void requiresGuestAndRoom() {
        assertThrows(InvalidBookingException.class, () -> builder().guest(null).build());
        assertThrows(InvalidBookingException.class, () -> builder().room(null).build());
    }

    @Test
    void requiresBothDatesInOrder() {
        assertThrows(InvalidDateRangeException.class, () -> builder().checkIn(null).build());
        assertThrows(InvalidDateRangeException.class, () -> builder().checkOut(null).build());
        assertThrows(InvalidDateRangeException.class, () -> builder().checkOut(start).build());
        assertThrows(InvalidDateRangeException.class, () -> builder().checkOut(start.minusDays(1)).build());
    }

    @Test
    void rejectsMaintenanceEvenWithoutService() {
        Room unavailable = new DoubleRoom(202, RoomStatus.MAINTENANCE);
        assertThrows(RoomNotAvailableException.class, () -> builder().room(unavailable).build());
    }
}
