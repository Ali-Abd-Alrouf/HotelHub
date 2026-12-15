package com.hotelhub.command;

import com.hotelhub.booking.Booking;
import com.hotelhub.booking.Extra;
import com.hotelhub.booking.InvalidBookingException;
import com.hotelhub.booking.InvalidStateTransitionException;
import com.hotelhub.booking.PaymentService;
import com.hotelhub.booking.RoomNotAvailableException;
import com.hotelhub.events.AuditLog;
import com.hotelhub.events.BookingEvent;
import com.hotelhub.events.BookingEvents;
import com.hotelhub.events.CleaningTask;
import com.hotelhub.events.Housekeeping;
import com.hotelhub.model.Email;
import com.hotelhub.model.Guest;
import com.hotelhub.model.MembershipLevel;
import com.hotelhub.model.Money;
import com.hotelhub.model.SingleRoom;
import com.hotelhub.payment.PayFastAdapter;
import com.hotelhub.payment.PaymentReceipt;
import com.hotelhub.pricing.PricingService;
import com.hotelhub.repository.InMemoryBookingRepository;
import com.hotelhub.repository.InMemoryCleaningTaskRepository;
import com.hotelhub.repository.InMemoryRoomRepository;
import com.hotelhub.service.BookingService;
import com.hotelhub.ui.Main;
import com.thirdparty.PayFastClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.hotelhub.events.AuditLog.CommandAction.*;
import static com.hotelhub.model.RoomStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandHistoryTest {
    private static final class CountingClient extends PayFastClient {
        int charges;
        int refunds;

        @Override
        public int makeTxn(String key, long cents, String currency) {
            charges++;
            return super.makeTxn(key, cents, currency);
        }

        @Override
        public int reverseTxn(String key, long cents) {
            refunds++;
            return super.reverseTxn(key, cents);
        }
    }

    private final LocalDate arrival = LocalDate.of(2026, 3, 10);
    private final LocalDate departure = arrival.plusDays(3);
    private final Guest guest = new Guest("Ali", new Email("ali@example.com"), "0590000000", MembershipLevel.REGULAR);
    private final CountingClient client = new CountingClient();
    private final PaymentService payments = new PaymentService(
            Map.of("PayFast", new PayFastAdapter(client, "demo")), "PayFast");
    private final InMemoryBookingRepository bookings = new InMemoryBookingRepository();
    private final SingleRoom room = new SingleRoom(101, AVAILABLE);
    private final InMemoryRoomRepository rooms = new InMemoryRoomRepository(List.of(room, new SingleRoom(102, AVAILABLE)));
    private final PricingService pricing = Main.createPricingService();
    private final Housekeeping housekeeping = new Housekeeping(rooms, new InMemoryCleaningTaskRepository());
    private final AuditLog audit = new AuditLog();
    private final BookingEvents events = new BookingEvents(System.err);
    private final Clock clock = fixed(arrival);
    private final BookingService service = on(clock);
    private final CommandHistory history = new CommandHistory(audit, clock);

    CommandHistoryTest() {
        events.register(audit);
        events.register(housekeeping);
    }

    private Clock fixed(LocalDate date) {
        return Clock.fixed(date.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    private BookingService on(Clock date) {
        return new BookingService(bookings, rooms, pricing, date, payments, Main.createRefundService(date), events);
    }

    private CreateBookingCommand create(int number) {
        return new CreateBookingCommand(service, guest, number, arrival, departure, Set.of(), null);
    }

    private Booking reserve(int number) {
        return service.createBooking(guest, number, arrival, departure);
    }

    private Booking checkIn(int number) {
        Booking booking = reserve(number);
        service.pay(booking.getId());
        service.checkIn(booking.getId());
        return booking;
    }

    private Booking checkOut() {
        Booking booking = checkIn(101);
        history.execute(new CheckOutCommand(service, housekeeping, booking.getId()));
        return booking;
    }

    @Test
    void u1UndoAndU2RedoCheckoutRepeatedly() {
        Booking booking = checkOut();
        PaymentReceipt receipt = booking.getPaymentReceipt().orElseThrow();
        Money total = booking.getTotal();
        Set<UUID> ids = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            assertEquals("CHECKED_OUT", booking.getStatus());
            assertEquals(DIRTY, room.getStatus());
            assertEquals(1, housekeeping.pendingTasks().size());
            CleaningTask task = housekeeping.pendingTasks().get(0);
            assertEquals(booking.getId(), task.getBookingId());
            assertTrue(ids.add(task.getId()));
            assertEquals(task.getId(), audit.lifecycleEntries().get(3 + 2 * i).eventId());

            history.undo();
            assertEquals("CHECKED_IN", booking.getStatus());
            assertEquals(OCCUPIED, room.getStatus());
            assertTrue(housekeeping.listTasks().isEmpty());
            assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
            history.redo();
            assertEquals("CHECKED_OUT", booking.getStatus());
            assertEquals(DIRTY, room.getStatus());
            assertEquals(1, housekeeping.listTasks().size());
            assertNotEquals(task.getId(), housekeeping.pendingTasks().get(0).getId());
            assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
            assertSame(total, booking.getTotal());
        }
        assertEquals(1, client.charges);
        assertEquals(0, client.refunds);
        assertEquals(10, audit.lifecycleEntries().stream().map(AuditLog.LifecycleEntry::eventId).distinct().count());
    }

    @ParameterizedTest
    @CsvSource({"1,174", "6,87"})
    void u3RefusesFullAndPartialRefundUndo(int day, long refund) {
        Clock when = fixed(arrival.withDayOfMonth(day));
        BookingService early = on(when);
        CommandHistory commands = new CommandHistory(audit, when);
        Booking booking = early.createBooking(guest, 101, arrival, departure);
        assertEquals(new Money(174), booking.getTotal());
        PaymentReceipt receipt = early.pay(booking.getId());
        commands.execute(new CancelBookingCommand(early, booking.getId()));
        assertEquals(new Money(refund), booking.getRefundedAmount());
        var before = audit.lifecycleEntries();
        for (int i = 0; i < 2; i++) {
            var error = assertThrows(InvalidBookingException.class, commands::undo);
            assertTrue(error.getMessage().contains("refund has already been issued"));
            assertTrue(commands.canUndo());
            assertFalse(commands.canRedo());
        }
        assertEquals("CANCELLED", booking.getStatus());
        assertFalse(booking.blocksAvailability());
        assertEquals(AVAILABLE, room.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertEquals(new Money(174), booking.getTotal());
        assertEquals(new Money(refund), booking.getRefundedAmount());
        assertEquals(1, client.charges);
        assertEquals(1, client.refunds);
        assertEquals(before, audit.lifecycleEntries());
        assertFalse(audit.commandEntries().get(1).successful());
        assertTrue(audit.commandEntries().get(1).outcome().contains("refund"));
    }

    @Test
    void emptyStacksReportRefusals() {
        assertThrows(CommandException.class, history::undo);
        assertThrows(CommandException.class, history::redo);
        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        assertTrue(audit.commandEntries().stream().noneMatch(AuditLog.CommandEntry::successful));
    }

    @Test
    void multipleLevelsMoveInLifoOrderAndAuditBothDirections() {
        CreateBookingCommand a = create(101);
        CreateBookingCommand b = create(102);
        history.execute(a);
        history.execute(b);
        Booking first = service.findBooking(a.bookingId());
        Booking second = service.findBooking(b.bookingId());
        var originalEvents = audit.lifecycleEntries();
        history.undo();
        assertEquals(List.of(first), bookings.findAll());
        history.undo();
        assertTrue(bookings.findAll().isEmpty());
        history.redo();
        assertEquals(List.of(first), bookings.findAll());
        history.redo();
        assertEquals(List.of(first, second), bookings.findAll());
        assertEquals(originalEvents, audit.lifecycleEntries().subList(0, 2));
        assertEquals(6, audit.lifecycleEntries().size());
        assertEquals(BookingEvent.Action.CREATION_UNDONE, audit.lifecycleEntries().get(2).action());
        var log = audit.commandEntries();
        assertEquals(List.of(EXECUTE, EXECUTE, UNDO, UNDO, REDO, REDO),
                log.stream().map(AuditLog.CommandEntry::action).toList());
        assertEquals(List.of(1L, 2L, 2L, 1L, 1L, 2L), log.stream().map(AuditLog.CommandEntry::bookingId).toList());
        for (var entry : log) {
            assertEquals(clock.instant(), entry.timestamp());
            assertEquals("CreateBookingCommand", entry.commandName());
            assertTrue(entry.successful());
        }
        assertThrows(UnsupportedOperationException.class, log::clear);
    }

    @Test
    void failedExecutionPreservesBothStacksAndNewSuccessClearsRedo() {
        history.execute(create(101));
        history.execute(create(102));
        history.undo();
        assertThrows(RoomNotAvailableException.class, () -> history.execute(create(101)));
        assertTrue(history.canUndo());
        assertTrue(history.canRedo());
        assertFalse(audit.commandEntries().get(3).successful());
        history.execute(create(102));
        assertFalse(history.canRedo());
        history.undo();
        history.undo();
        assertTrue(bookings.findAll().isEmpty());
    }

    @Test
    void redoCreationChecksConflictsThenRestoresOriginalPriceAndDetails() {
        var command = new CreateBookingCommand(service, guest, 101, arrival, departure,
                Set.of(Extra.EXTRA_BED), "Quiet room");
        history.execute(command);
        Booking original = service.findBooking(command.bookingId());
        Money total = original.getTotal();
        history.undo();
        pricing.setPolicy(Main.RAMADAN_OFFER);
        Booking another = reserve(101);
        assertThrows(RoomNotAvailableException.class, history::redo);
        assertFalse(history.canUndo());
        assertTrue(history.canRedo());
        assertEquals(List.of(another), bookings.findAll());
        service.cancel(another.getId());
        history.redo();
        assertSame(original, service.findBooking(command.bookingId()));
        assertSame(guest, original.getGuest());
        assertSame(total, original.getTotal());
        assertEquals("Quiet room", original.getSpecialRequests());
        assertEquals(Set.of(Extra.EXTRA_BED), original.getExtras());
        assertEquals(arrival, original.getDates().getCheckIn());
        assertEquals(departure, original.getDates().getCheckOut());
    }

    @Test
    void cannotRemovePaidBooking() {
        var command = create(101);
        history.execute(command);
        var receipt = service.pay(command.bookingId());
        assertThrows(InvalidStateTransitionException.class, history::undo);
        assertSame(receipt, service.findBooking(command.bookingId()).getPaymentReceipt().orElseThrow());
        assertEquals(0, client.refunds);
        assertTrue(history.canUndo());
    }

    @Test
    void checkInAndCheckoutSupportNestedReversalAndReapplication() {
        Booking booking = reserve(101);
        long id = booking.getId();
        PaymentReceipt receipt = service.pay(id);
        Money total = booking.getTotal();
        history.execute(new CheckInCommand(service, id));
        history.execute(new CheckOutCommand(service, housekeeping, id));
        history.undo();
        history.undo();
        assertEquals("CONFIRMED", booking.getStatus());
        assertEquals(AVAILABLE, room.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        history.redo();
        assertEquals("CHECKED_IN", booking.getStatus());
        assertEquals(OCCUPIED, room.getStatus());
        history.redo();
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(1, housekeeping.pendingTasks().size());
        assertEquals(1, client.charges);
        assertEquals(0, client.refunds);
        assertSame(total, booking.getTotal());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
    }

    @Test
    void checkInRedoRevalidatesRoom() {
        Booking booking = reserve(101);
        service.pay(booking.getId());
        history.execute(new CheckInCommand(service, booking.getId()));
        history.undo();
        room.checkIn();
        assertThrows(InvalidStateTransitionException.class, history::redo);
        assertTrue(history.canRedo());
        assertEquals("CONFIRMED", booking.getStatus());
        assertEquals(OCCUPIED, room.getStatus());
        assertEquals(1, client.charges);
    }

    @Test
    void reassignmentBlocksCheckInUndoWithoutLosingEitherStack() {
        Booking booking = reserve(101);
        service.pay(booking.getId());
        history.execute(new CheckInCommand(service, booking.getId()));
        history.execute(create(102));
        history.undo();
        room.checkOut();
        room.markCleaned();
        room.checkIn();
        var before = audit.lifecycleEntries();
        assertThrows(IllegalStateException.class, history::undo);
        assertEquals(before, audit.lifecycleEntries());
        assertTrue(history.canUndo());
        assertTrue(history.canRedo());
        assertEquals(OCCUPIED, room.getStatus());
        assertEquals("CHECKED_IN", booking.getStatus());
        assertEquals(1, client.charges);
        assertEquals(0, client.refunds);
        history.redo();
        assertEquals(2, bookings.findAll().size());
    }

    @Test
    void missingTaskBlocksCheckoutReversalBeforeRoomOrBookingChanges() {
        Booking booking = checkOut();
        CleaningTask task = housekeeping.pendingTasks().get(0);
        housekeeping.withdrawCheckoutTask(task.getId(), booking.getId(), room);
        var before = audit.lifecycleEntries();
        assertThrows(com.hotelhub.events.CleaningTaskException.class, history::undo);
        assertEquals(before, audit.lifecycleEntries());
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(DIRTY, room.getStatus());
        assertTrue(history.canUndo());
    }

    @Test
    void checkoutUndoPreservesOtherTasks() {
        UUID unrelated = service.checkOut(checkIn(102).getId());
        CleaningTask other = housekeeping.findTask(unrelated);
        checkOut();
        history.undo();
        assertEquals(List.of(other), housekeeping.listTasks());
        assertEquals(DIRTY, rooms.findByNumber(102).orElseThrow().getStatus());
    }

    @Test
    void completedTaskBlocksUndoWithoutPublishingSuccess() {
        Booking booking = checkOut();
        CleaningTask task = housekeeping.pendingTasks().get(0);
        housekeeping.completeTask(task.getId());
        var before = audit.lifecycleEntries();
        assertThrows(InvalidBookingException.class, history::undo);
        assertEquals(before, audit.lifecycleEntries());
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(AVAILABLE, room.getStatus());
        assertTrue(housekeeping.findTask(task.getId()).isCompleted());
        assertTrue(history.canUndo());
    }

    @Test
    void laterStayCannotBeOverwrittenEvenWhenDirtyAgain() {
        Booking booking = checkOut();
        room.markCleaned();
        room.checkIn();
        room.checkOut();
        assertThrows(IllegalStateException.class, history::undo);
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(DIRTY, room.getStatus());
        assertEquals(1, housekeeping.pendingTasks().size());
    }

    @Test
    void conflictingReservationPreventsCheckoutUndoBeforeTaskRemoval() {
        Booking booking = checkOut();
        Booking other = reserve(101);
        assertThrows(RoomNotAvailableException.class, history::undo);
        assertEquals(1, housekeeping.pendingTasks().size());
        assertEquals("CHECKED_OUT", booking.getStatus());
        assertEquals(DIRTY, room.getStatus());
        service.cancel(other.getId());
        history.undo();
        assertTrue(housekeeping.pendingTasks().isEmpty());
    }

    @Test
    void unpaidCancellationRestoresPendingAndCanBeRedone() {
        Booking booking = reserve(101);
        history.execute(new CancelBookingCommand(service, booking.getId()));
        assertEquals("CANCELLED", booking.getStatus());
        history.undo();
        assertEquals("PENDING", booking.getStatus());
        history.redo();
        assertEquals("CANCELLED", booking.getStatus());
        assertEquals(0, client.charges + client.refunds);
    }

    @Test
    void paidAfterUndoCannotBeCancelledByStaleRedo() {
        Booking booking = reserve(101);
        history.execute(new CancelBookingCommand(service, booking.getId()));
        history.undo();
        service.pay(booking.getId());
        assertThrows(InvalidBookingException.class, history::redo);
        assertTrue(history.canRedo());
        assertEquals("CONFIRMED", booking.getStatus());
        assertEquals(0, client.refunds);
    }

    @Test
    void zeroRefundUndoRechecksAvailabilityAndRetainsReceipt() {
        Booking booking = reserve(101);
        PaymentReceipt receipt = service.pay(booking.getId());
        history.execute(new CancelBookingCommand(service, booking.getId()));
        Booking other = reserve(101);
        assertThrows(RoomNotAvailableException.class, history::undo);
        assertEquals("CANCELLED", booking.getStatus());
        assertTrue(history.canUndo());
        service.cancel(other.getId());
        history.undo();
        assertEquals("CONFIRMED", booking.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertTrue(booking.blocksAvailability());
        history.redo();
        assertEquals("CANCELLED", booking.getStatus());
        assertSame(receipt, booking.getPaymentReceipt().orElseThrow());
        assertEquals(1, client.charges);
        assertEquals(0, client.refunds);
    }
}
