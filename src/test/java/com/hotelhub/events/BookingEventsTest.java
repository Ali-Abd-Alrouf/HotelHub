package com.hotelhub.events;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.InvalidStateTransitionException;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Room;
import com.hotelhub.model.RoomStateException;
import com.hotelhub.model.RoomStatus;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.model.SuiteRoom;
import com.hotelhub.payment.PayFastAdapter;
import com.hotelhub.payment.PaymentException;
import com.hotelhub.payment.RefundException;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryCleaningTaskRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import com.thirdparty.PayFastClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.hotelhub.events.BookingEvent.Action.*;
import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingEventsTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-03-10T12:00:00Z"), ZoneOffset.UTC);
    private final LocalDate today = LocalDate.now(clock);
    private final Guest guest = new Guest("Dana", new Email("dana@example.com"), "0590000000", MembershipLevel.REGULAR);
    private final Room first = new SingleRoom(101, AVAILABLE);
    private final Room second = new SingleRoom(102, AVAILABLE);
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(
            List.of(first, second, new SuiteRoom(301, AVAILABLE)));
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final Housekeeping housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
    private final AuditLog audit = new AuditLog();
    private final ByteArrayOutputStream messages = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();
    private final BookingEvents events = new BookingEvents(new PrintStream(errors));
    private final List<BookingEvent> received = new ArrayList<>();
    private final BookingService service = serviceWith(Main.createPaymentService());

    BookingEventsTest() {
        PrintStream output = new PrintStream(messages);
        EmailListener email = new EmailListener(output);
        events.register(email);
        events.register(email);
        events.register(new SmsListener(output));
        events.register(housekeeping);
        events.register(audit);
        events.register(received::add);
    }

    private BookingService serviceWith(PaymentService payments) {
        return new BookingService(bookings, rooms, Main.createPricingService(), clock,
                payments, Main.createRefundService(clock), events);
    }

    private Booking reserve(int number) {
        return service.createBooking(guest, number, today, today.plusDays(3));
    }

    private Booking stay(int number) {
        Booking booking = reserve(number);
        service.pay(booking.getId());
        service.checkIn(booking.getId());
        return booking;
    }

    private void assertNotifications(long id, int number, String... states) {
        List<String> expected = new ArrayList<>();
        for (String state : states) {
            String body = "Booking #" + id + " - Room " + number + " - " + state;
            expected.add("[EMAIL] To: dana@example.com");
            expected.add(body);
            expected.add("[SMS] To: 0590000000");
            expected.add(body);
        }
        assertEquals(expected, messages.toString().lines().toList());
    }

    @Test
    void l5FullLifecycleWithPayFast() {
        events.register(event -> {
            Booking saved = bookings.findById(event.bookingId()).orElseThrow();
            assertEquals(event.newState(), saved.getStatus());
        });
        Booking booking = stay(101);
        assertTrue(housekeeping.listTasks().isEmpty());
        UUID checkout = service.checkOut(booking.getId());
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(DIRTY, first.getStatus());
        CleaningTask task = housekeeping.findTask(checkout);
        assertEquals(List.of(task), housekeeping.pendingTasks());
        assertEquals(booking.getId(), task.getBookingId());
        assertEquals(101, task.getRoomNumber());
        assertEquals(clock.instant(), task.getCreatedAt());
        assertNotifications(booking.getId(), 101, "PENDING", "CONFIRMED", "CHECKED_IN", "CHECKED_OUT");

        var entries = audit.lifecycleEntries();
        assertEquals(List.of(CREATED, PAYMENT_CONFIRMED, CHECKED_IN, CHECKED_OUT),
                entries.stream().map(AuditLog.LifecycleEntry::action).toList());
        assertEquals(List.of("PENDING", "CONFIRMED", "CHECKED_IN", "CHECKED_OUT"),
                entries.stream().map(AuditLog.LifecycleEntry::newState).toList());
        assertNull(entries.get(0).previousState());
        assertEquals(4, received.size());
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            assertEquals(booking.getId(), entry.bookingId());
            assertEquals(101, entry.roomNumber());
            assertEquals(clock.instant(), entry.timestamp());
            assertEquals(received.get(i).newState(), entry.newState());
            assertEquals(received.get(i).eventId(), entry.eventId());
            if (i > 0) {
                assertEquals(entries.get(i - 1).newState(), entry.previousState());
            }
        }
        assertThrows(UnsupportedOperationException.class, entries::clear);
        assertTrue(errors.toString().isEmpty());
    }

    @Test
    void l6CompleteTaskLeavesBookingCheckedOut() {
        Booking booking = stay(101);
        UUID id = service.checkOut(booking.getId());
        housekeeping.completeTask(id);
        assertEquals(AVAILABLE, first.getStatus());
        assertTrue(housekeeping.findTask(id).isCompleted());
        assertTrue(housekeeping.pendingTasks().isEmpty());
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(4, audit.lifecycleEntries().size());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void l7NoPhoneMeansEmailOnly(String phone) {
        Guest noPhone = new Guest("Ali", new Email("ali@example.com"), phone, MembershipLevel.REGULAR);
        Booking booking = service.createBooking(noPhone, 101, today, today.plusDays(1));
        service.pay(booking.getId());
        assertEquals("CONFIRMED", booking.getStatus());
        String body = "Booking #" + booking.getId() + " - Room 101 - ";
        assertEquals(List.of("[EMAIL] To: ali@example.com", body + "PENDING",
                "[EMAIL] To: ali@example.com", body + "CONFIRMED"), messages.toString().lines().toList());
        assertEquals(2, audit.lifecycleEntries().size());
    }

    @Test
    void noShowDoesNotRequestCleaning() {
        Booking booking = reserve(102);
        service.pay(booking.getId());
        service.markNoShow(booking.getId());
        assertNotifications(booking.getId(), 102, "PENDING", "CONFIRMED", "NO_SHOW");
        assertEquals(NO_SHOW, audit.lifecycleEntries().get(2).action());
        assertTrue(housekeeping.listTasks().isEmpty());
    }

    @Test
    void rejectedOperationsAndCancelledReservation() {
        Booking booking = reserve(101);
        assertThrows(RoomNotAvailableException.class, () -> reserve(101));
        assertThrows(InvalidStateTransitionException.class, () -> service.checkIn(booking.getId()));
        assertThrows(InvalidStateTransitionException.class, () -> service.checkOut(booking.getId()));
        service.cancel(booking.getId());
        assertThrows(InvalidStateTransitionException.class, () -> service.cancel(booking.getId()));
        assertNotifications(booking.getId(), 101, "PENDING", "CANCELLED");
        assertEquals(2, audit.lifecycleEntries().size());
        assertEquals(CANCELLED, received.get(1).action());
        assertEquals("PENDING", received.get(1).previousState());
        assertTrue(housekeeping.listTasks().isEmpty());
    }

    @Test
    void replayAndRepeatedCheckoutDoNotDuplicateDeliveryOrTasks() {
        Booking booking = stay(101);
        UUID id = service.checkOut(booking.getId());
        BookingEvent checkout = received.get(3);
        events.publish(checkout);
        housekeeping.onEvent(checkout);
        audit.onEvent(checkout);
        assertThrows(InvalidStateTransitionException.class, () -> service.checkOut(booking.getId()));
        assertNotifications(booking.getId(), 101, "PENDING", "CONFIRMED", "CHECKED_IN", "CHECKED_OUT");
        assertEquals(4, received.size());
        assertEquals(4, audit.lifecycleEntries().size());
        assertEquals(List.of(housekeeping.findTask(id)), housekeeping.listTasks());
    }

    @Test
    void tasksAreIndependentAndCollectionsAreReadOnly() {
        UUID a = service.checkOut(stay(101).getId());
        UUID b = service.checkOut(stay(102).getId());
        assertNotEquals(a, b);
        assertThrows(UnsupportedOperationException.class, () -> housekeeping.listTasks().clear());
        assertThrows(UnsupportedOperationException.class, () -> housekeeping.pendingTasks().clear());
        assertThrows(CleaningTaskException.class, () -> housekeeping.completeTask(UUID.randomUUID()));
        assertEquals(2, housekeeping.pendingTasks().size());
        housekeeping.completeTask(a);
        first.checkIn();
        assertThrows(CleaningTaskException.class, () -> housekeeping.completeTask(a));
        assertEquals(OCCUPIED, first.getStatus());
        assertEquals(DIRTY, second.getStatus());
        assertEquals(List.of(housekeeping.findTask(b)), housekeeping.pendingTasks());
    }

    @Test
    void occupiedRoomCannotBeCleanedByOutstandingTask() {
        UUID id = service.checkOut(stay(101).getId());
        first.markCleaned();
        first.checkIn();
        assertThrows(RoomStateException.class, () -> housekeeping.completeTask(id));
        assertFalse(housekeeping.findTask(id).isCompleted());
        assertEquals(OCCUPIED, first.getStatus());
    }

    @Test
    void taskRejectsUnrelatedRoomAndMaintenance() {
        UUID id = service.checkOut(stay(101).getId());
        CleaningTask task = housekeeping.findTask(id);
        Room maintenance = new SingleRoom(101, MAINTENANCE);
        assertThrows(RoomStateException.class, () -> task.complete(maintenance));
        assertThrows(CleaningTaskException.class, () -> task.complete(second));
        assertFalse(task.isCompleted());
        assertEquals(MAINTENANCE, maintenance.getStatus());
        assertEquals(DIRTY, first.getStatus());
        assertEquals(AVAILABLE, second.getStatus());
    }

    @Test
    void declinedPaymentDoesNotPublishConfirmation() {
        Booking booking = service.createBooking(guest, 301, today, today.plusDays(20));
        service.selectGateway("GlobalPay");
        assertThrows(PaymentException.class, () -> service.pay(booking.getId()));
        assertNotifications(booking.getId(), 301, "PENDING");
        assertEquals(1, audit.lifecycleEntries().size());
        assertEquals(CREATED, received.get(0).action());
    }

    private static final class CountingClient extends PayFastClient {
        int charges;
        int refunds;
        boolean rejectRefund;

        @Override
        public int makeTxn(String key, long cents, String currency) {
            charges++;
            return super.makeTxn(key, cents, currency);
        }

        @Override
        public int reverseTxn(String key, long cents) {
            refunds++;
            return super.reverseTxn(key, rejectRefund ? 0 : cents);
        }
    }

    @Test
    void failedRefundAndBrokenListenerCannotRepeatFinancialActions() {
        CountingClient client = new CountingClient();
        BookingService workflow = serviceWith(new PaymentService(
                Map.of("fast", new PayFastAdapter(client, "demo")), "fast"));
        events.register(event -> { throw new IllegalStateException("Unavailable notification channel"); });
        List<BookingEvent> lastListener = new ArrayList<>();
        events.register(lastListener::add);
        Booking booking = workflow.createBooking(guest, 101, today.plusDays(9), today.plusDays(12));
        long id = booking.getId();
        workflow.pay(id);
        assertThrows(InvalidStateTransitionException.class, () -> workflow.pay(id));
        client.rejectRefund = true;
        assertThrows(RefundException.class, () -> workflow.cancel(id));
        assertEquals("CONFIRMED", booking.getStatus());
        assertNotifications(id, 101, "PENDING", "CONFIRMED");
        assertEquals(2, audit.lifecycleEntries().size());
        assertEquals(1, client.refunds);
        client.rejectRefund = false;
        workflow.cancel(id);
        assertThrows(InvalidStateTransitionException.class, () -> workflow.cancel(id));
        assertEquals(1, client.charges);
        assertEquals(2, client.refunds);
        assertEquals(3, errors.toString().lines().count());
        assertEquals(received, lastListener);
        assertEquals(3, audit.lifecycleEntries().size());
        assertEquals("CONFIRMED", received.get(2).previousState());
        assertNotifications(id, 101, "PENDING", "CONFIRMED", "CANCELLED");
        assertTrue(housekeeping.listTasks().isEmpty());
    }
}
