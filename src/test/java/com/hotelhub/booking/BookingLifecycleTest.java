package com.hotelhub.booking;

import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.payment.PayFastAdapter;
import com.thirdparty.PayFastClient;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingLifecycleTest {
    private final LocalDate arrival = LocalDate.of(2026, 3, 10);
    private final LocalDate departure = arrival.plusDays(3);
    private final Guest guest = new Guest("Dana", new Email("dana@example.com"), null, MembershipLevel.GOLD);
    private final Room room = new SingleRoom(101, AVAILABLE);
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(List.of(room));
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final BookingService service = on(arrival);
    private final Booking booking = service.createBooking(guest, 101, arrival, departure,
            Set.of(Extra.EXTRA_BED), "Quiet room");
    private final long id = booking.getId();
    private final Money total = booking.getTotal();

    private BookingService on(LocalDate date) {
        Clock clock = Clock.fixed(date.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        return Main.createBookingService(bookings, rooms, Main.createPricingService(), clock);
    }

    private void confirm() {
        booking.pay(() -> {
            assertEquals("PENDING", booking.getStatus());
            return new PayFastAdapter(new PayFastClient(), "test").pay(total, "Booking-" + id);
        });
        assertEquals("CONFIRMED", booking.getStatus());
    }

    private void checkIn() {
        confirm();
        service.checkIn(id);
        assertEquals("CHECKED_IN", booking.getStatus());
        assertEquals(OCCUPIED, room.getStatus());
    }

    private void rejected(String operation, Executable attempt) {
        String before = booking.getStatus();
        RoomStatus physical = room.getStatus();
        var error = assertThrows(InvalidStateTransitionException.class, attempt);
        assertTrue(error.getMessage().contains(before));
        assertTrue(error.getMessage().contains(operation));
        assertEquals(before, booking.getStatus());
        assertEquals(physical, room.getStatus());
        assertSame(total, booking.getTotal());
        assertEquals(List.of(booking), bookings.findAll());
    }

    private void rejectPayment() {
        rejected("pay", () -> booking.pay(() -> fail("Ineligible charge")));
    }

    private void rejectCancellation() {
        rejected("cancel", () -> booking.cancel(() -> fail("Ineligible refund")));
    }

    private void verifyTerminal(String status, RoomStatus physical) {
        assertEquals(status, booking.getStatus());
        assertEquals(physical, room.getStatus());
        rejectPayment();
        rejectCancellation();
        rejected("check in", () -> service.checkIn(id));
        rejected("check out", () -> service.checkOut(id));
        rejected("mark no-show", () -> service.markNoShow(id));
        Booking replacement = service.createBooking(guest, 101, arrival.plusDays(1), departure);
        assertEquals(List.of(booking, replacement), bookings.findAll());
        assertSame(booking, bookings.findById(id).orElseThrow());
        assertEquals(status, booking.getStatus());
        assertEquals(physical, room.getStatus());
    }

    private void assertOverlapBlocked() {
        assertThrows(RoomNotAvailableException.class,
                () -> service.createBooking(guest, 101, arrival.plusDays(1), departure));
        assertEquals(List.of(booking), bookings.findAll());
    }

    @Test
    void l4PendingCheckInIsRejected() {
        assertEquals("PENDING", booking.getStatus());
        rejected("check in", () -> service.checkIn(id));
        assertEquals(AVAILABLE, room.getStatus());
    }

    @Test
    void pendingCannotCheckOutOrBeMarkedAbsent() {
        rejected("check out", () -> service.checkOut(id));
        rejected("mark no-show", () -> service.markNoShow(id));
    }

    @Test
    void failedPaymentLeavesPendingAndAllowsRetry() {
        rejected("pay", () -> booking.pay(() -> null));
        assertThrows(IllegalStateException.class, () -> booking.pay(() -> {
            throw new IllegalStateException("Processor unavailable");
        }));
        assertEquals("PENDING", booking.getStatus());
        confirm();
        rejectPayment();
        rejected("check out", () -> service.checkOut(id));
    }

    @Test
    void pendingCancellationSkipsRefund() {
        booking.cancel(() -> fail("Pending cancellation must not refund"));
        verifyTerminal("CANCELLED", AVAILABLE);
    }

    @Test
    void serviceCancelsPendingReservation() {
        service.cancel(id);
        assertEquals("CANCELLED", booking.getStatus());
        rejected("cancel", () -> service.cancel(id));
    }

    @Test
    void confirmedCancellationRequiresCompletedRefundHandling() {
        confirm();
        rejected("cancel", () -> booking.cancel(null));
        rejected("cancel", () -> booking.cancel(() -> null));
        assertThrows(IllegalStateException.class, () -> booking.cancel(() -> {
            throw new IllegalStateException("Refund unavailable");
        }));
        assertEquals("CONFIRMED", booking.getStatus());
        assertOverlapBlocked();
        booking.cancel(() -> {
            assertEquals("CONFIRMED", booking.getStatus());
            return total;
        });
        verifyTerminal("CANCELLED", AVAILABLE);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 1})
    void checkInRequiresArrivalDate(int offset) {
        confirm();
        rejected("check in", () -> on(arrival.plusDays(offset)).checkIn(id));
    }

    @ParameterizedTest
    @EnumSource(value = RoomStatus.class, names = {"DIRTY", "OCCUPIED"})
    void checkInRequiresAvailableRoom(RoomStatus status) {
        confirm();
        room.checkIn();
        if (status == DIRTY) {
            room.checkOut();
        }
        assertEquals(status, room.getStatus());
        rejected("check in", () -> service.checkIn(id));
    }

    @Test
    void maintenanceCannotBeReservedOrCheckedInto() {
        // Room has no maintenance setter, so exercise the confirmed guard directly too.
        Room maintenance = new SingleRoom(102, MAINTENANCE);
        assertThrows(RoomNotAvailableException.class, () ->
                new BookingBuilder(2, Main.createPricingService()).guest(guest).room(maintenance)
                        .checkIn(arrival).checkOut(departure).build());
        assertThrows(InvalidStateTransitionException.class, () ->
                new ConfirmedState().checkIn(maintenance, arrival, arrival));
        assertEquals(MAINTENANCE, maintenance.getStatus());
    }

    @Test
    void checkedInCanOnlyCheckOutAndEarlyCheckoutIsAllowed() {
        checkIn();
        rejectPayment();
        rejectCancellation();
        rejected("check in", () -> service.checkIn(id));
        rejected("mark no-show", () -> service.markNoShow(id));
        service.checkOut(id);
        verifyTerminal("CHECKED_OUT", DIRTY);
        assertSame(guest, booking.getGuest());
        assertSame(room, booking.getRoom());
        assertEquals(new DateRange(arrival, departure), booking.getDates());
        assertEquals(Set.of(Extra.EXTRA_BED), booking.getExtras());
        assertEquals("Quiet room", booking.getSpecialRequests());
        assertSame(total, booking.getTotal());
    }

    @Test
    void failedRoomCheckoutDoesNotCompleteBooking() {
        checkIn();
        room.checkOut();
        rejected("check out", () -> service.checkOut(id));
    }

    @Test
    void cannotMarkNoShowBeforeArrival() {
        confirm();
        rejected("mark no-show", () -> on(arrival.minusDays(1)).markNoShow(id));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void noShowOnOrAfterArrivalLeavesRoomUntouched(int offset) {
        confirm();
        room.checkIn();
        room.checkOut();
        on(arrival.plusDays(offset)).markNoShow(id);
        verifyTerminal("NO_SHOW", DIRTY);
    }

    @Test
    void activeStatesBlockOverlapButAllowAdjacentReservation() {
        assertOverlapBlocked();
        confirm();
        assertOverlapBlocked();
        service.checkIn(id);
        assertOverlapBlocked();
        Booking next = service.createBooking(guest, 101, departure, departure.plusDays(1));
        assertEquals(List.of(booking, next), bookings.findAll());
        on(departure).checkOut(id);
        assertEquals(DIRTY, room.getStatus());
        assertEquals("PENDING", next.getStatus());
    }

    @Test
    void unknownIdCannotChangeAnyBooking() {
        assertThrows(InvalidBookingException.class, () -> service.checkIn(id + 1));
        assertEquals("PENDING", booking.getStatus());
        assertEquals(AVAILABLE, room.getStatus());
        assertEquals(List.of(booking), bookings.findAll());
    }
}
